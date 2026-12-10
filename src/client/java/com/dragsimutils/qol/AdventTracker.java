package com.dragsimutils.qol;

import com.dragsimutils.hud.HudCard;
import com.dragsimutils.hud.HudLayout;
import com.dragsimutils.hud.TrackerHud;
import com.dragsimutils.ui.Module;
import com.dragsimutils.ui.Setting;
import com.dragsimutils.ui.Theme;
import com.dragsimutils.zealots.Zealots;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Today's Advent Calendar quests, on screen.
 *
 * The calendar menu is the source of truth: every time it is open, the present that
 * lists "Your daily quests" is read and its numbers replace what the HUD shows. Between
 * visits, kills you make are added to the matching kill quest so the HUD keeps moving.
 * Those live additions are an estimate, marked with "~", and are thrown away the next
 * time the calendar is read.
 *
 * A kill is yours if you hit the mob shortly before it died, or if the Zealot Tracker
 * credited it to you (scythe bolts and roses never "hit" in the client's eyes).
 */
public final class AdventTracker {
    private AdventTracker() { }

    private static final String TITLE = "Advent Calendar";
    private static final String QUESTS_HEADER = "Your daily quests";
    private static final Pattern PRESENT = Pattern.compile("Present Day (\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROGRESS = Pattern.compile("^([A-Za-z][A-Za-z' ]*?[A-Za-z])\\s*[^A-Za-z0-9]*?\\s*([\\d,]+)\\s*/\\s*([\\d,]+)\\s*$");
    private static final Pattern DONE_LINE = Pattern.compile("^([A-Za-z][A-Za-z' ]*?[A-Za-z])\\s*.*(?:✔|✓|COMPLETE).*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME_TO = Pattern.compile("^Time to complete:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DUE = Pattern.compile("by (January|February|March|April|May|June|July|August|September|October|November|December) (\\d{1,2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIER = Pattern.compile("^(?:[^A-Za-z]*)([A-Z]+ PRESENT)\\s*$");
    private static final Pattern KILL_WORDS = Pattern.compile("\\s+(slain|killed|kills|defeated)$", Pattern.CASE_INSENSITIVE);

    private static final long HIT_MS = 3_000;
    private static final double DEATH_RANGE = 24.0;
    private static final int SCAN_EVERY = 10;

    private static boolean enabled = true;
    private static boolean hideWhenDone = true;
    private static boolean liveCounting = true;

    static final class Quest {
        String label;
        long current;
        long goal;
        boolean done;
        long live;
    }

    static final class State {
        int day;
        String tier;
        String timeToComplete;
        String dueDate;
        long readAt;
        List<Quest> quests = new ArrayList<>();
    }

    private static State state;
    private static final Map<Integer, Long> hits = new HashMap<>();
    private static final Map<Integer, String> hitNames = new HashMap<>();
    private static final Set<Integer> credited = new LinkedHashSet<>();
    private static int tickN;

    /** A named mob removed without being seen to die; one of your arrows may still explain it. */
    private record Removed(Entity entity, net.minecraft.world.phys.Vec3 at, long since) { }
    private static final Map<Integer, Removed> removed = new HashMap<>();
    private static final long REMOVED_MS = 600;

    public static Module module() {
        return new Module("advent.tracker", "Advent Calendar",
                "Shows today's Advent Calendar quests and their progress. Open /advent to update it.", "General",
                () -> enabled, v -> enabled = v,
                List.of(
                        new Setting.Toggle("Count kills live", "Add your kills to kill quests between calendar visits, marked with ~.",
                                () -> liveCounting, v -> liveCounting = v),
                        new Setting.Toggle("Hide when complete", "Hide the HUD once every quest is done.",
                                () -> hideWhenDone, v -> hideWhenDone = v),
                        new Setting.Action("Forget quests", "Clear the saved quests until the calendar is opened again.",
                                "Clear", AdventTracker::forget)));
    }

    public static void init() {
        load();
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (enabled && liveCounting && entity instanceof LivingEntity && entity.getCustomName() != null) {
                hits.put(entity.getId(), System.currentTimeMillis());
                hitNames.put(entity.getId(), name(entity));
            }
            return InteractionResult.PASS;
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!enabled || mc.player == null) return;
            if (hits.containsKey(entity.getId())) {
                if (entity.position().distanceTo(mc.player.position()) <= DEATH_RANGE) maybeCredit(entity);
                return;
            }
            if (liveCounting && state != null && entity instanceof LivingEntity && entity.getCustomName() != null
                    && !Zealots.isTracked(entity) && !credited.contains(entity.getId())) {
                removed.put(entity.getId(), new Removed(entity, entity.position(), System.currentTimeMillis()));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(AdventTracker::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("dragsimutils", "advent"), (g, delta) -> draw(g));
        HudLayout.register("advent.tracker", "Advent Calendar", 0.006f, 0.56f,
                (g, font, x, y, sample) -> drawAt(g, font, x, y, sample));
    }

    /** Called by the Zealot Tracker for every zealot or bruiser kill it credits to you. */
    public static void zealotKill(Entity e) {
        if (!enabled || !liveCounting) return;
        if (!credited.add(e.getId())) return;
        trim();
        countKill(name(e));
    }

    private static void tick(Minecraft mc) {
        if (!enabled || mc.player == null || mc.level == null) return;
        tickN++;
        if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && tickN % SCAN_EVERY == 0
                && Zealots.strip(s.getTitle().getString()).contains(TITLE)) {
            read(s);
        }
        if (!liveCounting || state == null) return;
        long now = System.currentTimeMillis();
        Iterator<Removed> gone = removed.values().iterator();
        while (gone.hasNext()) {
            Removed r = gone.next();
            if (credited.contains(r.entity().getId())) {
                gone.remove();
            } else if (com.dragsimutils.zealots.ZealotTracker.arrowExplains(r.at())) {
                gone.remove();
                credited.add(r.entity().getId());
                trim();
                countKill(name(r.entity()));
            } else if (now - r.since() > REMOVED_MS) {
                gone.remove();
            }
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le) || !le.isDeadOrDying() || e.getCustomName() == null) continue;
            if (hits.containsKey(e.getId())) {
                maybeCredit(e);
            } else if (!Zealots.isTracked(e) && !credited.contains(e.getId())
                    && com.dragsimutils.zealots.ZealotTracker.arrowExplains(e.position())) {
                credited.add(e.getId());
                trim();
                countKill(name(e));
            }
        }
        Iterator<Map.Entry<Integer, Long>> it = hits.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Long> hit = it.next();
            if (now - hit.getValue() > HIT_MS) {
                hitNames.remove(hit.getKey());
                it.remove();
            }
        }
    }

    private static void maybeCredit(Entity e) {
        Long at = hits.get(e.getId());
        if (at == null || System.currentTimeMillis() - at > HIT_MS) return;
        if (!liveCounting || !credited.add(e.getId())) return;
        trim();
        String n = name(e);
        countKill(n.isEmpty() ? hitNames.getOrDefault(e.getId(), "") : n);
    }

    private static void trim() {
        Iterator<Integer> old = credited.iterator();
        while (credited.size() > 512) {
            old.next();
            old.remove();
        }
    }

    private static String name(Entity e) {
        Component n = e.getCustomName();
        return n == null ? "" : Zealots.strip(n.getString()).toLowerCase(Locale.ROOT);
    }

    private static void countKill(String entityName) {
        if (state == null || entityName.isEmpty()) return;
        Quest best = null;
        int bestLen = -1;
        for (Quest q : state.quests) {
            String key = killKey(q.label);
            if (key == null) continue;
            if (entityName.contains(key) && key.length() > bestLen) {
                best = q;
                bestLen = key.length();
            }
        }
        if (best == null || best.done) return;
        best.live++;
        if (best.goal > 0 && best.current + best.live >= best.goal) best.done = true;
        save();
    }

    /** "Zealot Bruisers slain" -> "zealot bruiser"; null for quests that are not about kills. */
    static String killKey(String label) {
        Matcher m = KILL_WORDS.matcher(label.trim());
        if (!m.find()) return null;
        String subject = label.trim().substring(0, m.start()).trim().toLowerCase(Locale.ROOT);
        if (subject.isEmpty()) return null;
        if (subject.endsWith("ies")) return subject.substring(0, subject.length() - 3) + "y";
        if (subject.endsWith("s") && !subject.endsWith("ss")) return subject.substring(0, subject.length() - 1);
        return subject;
    }

    // ── reading the calendar ──────────────────────────────────────────────────

    private static void read(AbstractContainerScreen<?> screen) {
        Minecraft mc = Minecraft.getInstance();
        Container playerInv = mc.player.getInventory();
        State best = null;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container == playerInv) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            State parsed = parse(stack);
            if (parsed == null) continue;
            boolean better = best == null
                    || (allDone(best) && !allDone(parsed))
                    || (allDone(best) == allDone(parsed) && parsed.day > best.day);
            if (better) best = parsed;
        }
        if (best == null || same(best, state)) return;
        state = best;
        save();
    }

    private static State parse(ItemStack stack) {
        Matcher day = PRESENT.matcher(Zealots.strip(stack.getHoverName().getString()));
        if (!day.find()) return null;
        List<String> lines = tooltip(stack);
        int start = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(QUESTS_HEADER)) {
                start = i + 1;
                break;
            }
        }
        if (start < 0) return null;

        State s = new State();
        s.day = Integer.parseInt(day.group(1));
        s.readAt = System.currentTimeMillis();
        for (String line : lines) {
            Matcher tier = TIER.matcher(line);
            if (tier.matches() && s.tier == null) s.tier = cap(tier.group(1));
            Matcher due = DUE.matcher(line);
            if (due.find()) s.dueDate = due.group(1) + " " + due.group(2);
        }
        for (int i = start; i < lines.size(); i++) {
            String line = lines.get(i);
            Matcher t = TIME_TO.matcher(line);
            if (t.matches()) {
                s.timeToComplete = t.group(1).trim();
                break;
            }
            if (line.startsWith("Featured") || line.startsWith("Right-click") || line.startsWith("Complete all")) break;
            Matcher p = PROGRESS.matcher(line);
            if (p.matches()) {
                Quest q = new Quest();
                q.label = p.group(1).trim();
                q.current = num(p.group(2));
                q.goal = num(p.group(3));
                q.done = q.goal > 0 && q.current >= q.goal;
                s.quests.add(q);
                continue;
            }
            Matcher d = DONE_LINE.matcher(line);
            if (d.matches()) {
                Quest q = new Quest();
                q.label = d.group(1).trim();
                q.done = true;
                s.quests.add(q);
            }
        }
        return s.quests.isEmpty() ? null : s;
    }

    private static boolean same(State a, State b) {
        if (b == null || a.day != b.day || a.quests.size() != b.quests.size()) return false;
        for (int i = 0; i < a.quests.size(); i++) {
            Quest x = a.quests.get(i), y = b.quests.get(i);
            if (!x.label.equals(y.label) || x.current != y.current || x.goal != y.goal || x.done != y.done || y.live != 0) return false;
        }
        return true;
    }

    private static List<String> tooltip(ItemStack s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        List<String> out = new ArrayList<>();
        for (Component c : s.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)) {
            String line = Zealots.strip(c.getString()).trim();
            if (!line.isBlank()) out.add(line);
        }
        return out;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String cap(String s) {
        String lower = s.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static boolean allDone(State s) {
        for (Quest q : s.quests) if (!q.done) return false;
        return true;
    }

    // ── deadline ──────────────────────────────────────────────────────────────

    private static LocalDateTime deadline(State s) {
        if (s.dueDate == null) return null;
        try {
            String[] parts = s.dueDate.split(" ");
            Month month = Month.valueOf(parts[0].toUpperCase(Locale.ROOT));
            int dayOfMonth = Integer.parseInt(parts[1]);
            LocalDate readOn = java.time.Instant.ofEpochMilli(s.readAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            LocalDate due = LocalDate.of(readOn.getYear(), month, dayOfMonth);
            if (due.isBefore(readOn.minusDays(180))) due = due.plusYears(1);
            return due.plusDays(1).atStartOfDay();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean expired(State s) {
        LocalDateTime end = deadline(s);
        return end != null && LocalDateTime.now().isAfter(end);
    }

    private static String left(LocalDateTime end) {
        Duration d = Duration.between(LocalDateTime.now(), end);
        if (d.isNegative()) return "ended";
        long h = d.toHours();
        long m = d.toMinutesPart();
        return h >= 24 ? (h / 24) + "d " + (h % 24) + "h" : h + "h " + m + "m";
    }

    // ── drawing ───────────────────────────────────────────────────────────────

    private static void draw(GuiGraphicsExtractor g) {
        if (!enabled || state == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) return;
        if (expired(state)) return;
        if (hideWhenDone && allDone(state)) return;
        HudLayout.draw("advent.tracker", g, mc.font, false);
    }

    private static int[] drawAt(GuiGraphicsExtractor g, Font font, int x, int y, boolean sample) {
        List<HudCard.Row> rows = new ArrayList<>();
        String title = "Advent";
        String tier = "";
        if (sample || state == null) {
            title = "Advent · Day 9";
            tier = "Medium";
            rows.add(new HudCard.Row("Zealot Bruisers slain", "203/1,000 §8· §720%"));
            rows.add(new HudCard.Row("Obsidian Defenders slain", "3/1,000 §8· §70%"));
            rows.add(new HudCard.Row("Zealot kills", "§7~§f211/2,500 §8· §78%"));
            rows.add(new HudCard.Row("Due", "Dec 10 §8· §79h 30m", Theme.muted()));
        } else {
            title = "Advent · Day " + state.day;
            tier = state.tier == null ? "" : state.tier.replace(" present", "");
            for (Quest q : state.quests) rows.add(row(q));
            LocalDateTime end = deadline(state);
            if (end != null) {
                rows.add(new HudCard.Row("Due", shortDate(state.dueDate) + " §8· §7" + left(end), Theme.muted()));
            } else if (state.timeToComplete != null) {
                rows.add(new HudCard.Row("Time to complete", state.timeToComplete, Theme.muted()));
            }
        }
        return TrackerHud.draw(g, font, x, y, title, tier, Theme.muted(), rows, -1);
    }

    private static HudCard.Row row(Quest q) {
        if (q.done) {
            String value = q.goal > 0 ? "✔ " + fmt(q.goal) + "/" + fmt(q.goal) : "✔ Done";
            return new HudCard.Row(q.label, value, Theme.pos());
        }
        long now = q.current + q.live;
        int pct = q.goal > 0 ? (int) Math.min(100, now * 100 / q.goal) : 0;
        String value = (q.live > 0 ? "§7~§f" : "") + fmt(now) + "/" + fmt(q.goal) + " §8· §7" + pct + "%";
        return new HudCard.Row(q.label, value);
    }

    private static String shortDate(String due) {
        String[] parts = due.split(" ");
        return parts[0].substring(0, 3) + " " + parts[1];
    }

    private static String fmt(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    // ── saving ────────────────────────────────────────────────────────────────

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("dragsimutils/advent.json");
    }

    private static void forget() {
        state = null;
        try {
            Files.deleteIfExists(file());
        } catch (Exception ignored) {
        }
    }

    private static void load() {
        try {
            if (!Files.isRegularFile(file())) return;
            State s = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), State.class);
            if (s != null && s.quests != null && !s.quests.isEmpty()) state = s;
        } catch (Exception e) {
            System.err.println("[Dragsim Utils] could not read advent quests: " + e);
        }
    }

    private static void save() {
        if (state == null) return;
        try {
            Path target = file();
            Files.createDirectories(target.getParent());
            Files.writeString(target, new Gson().toJson(state), StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.err.println("[Dragsim Utils] could not save advent quests: " + e);
        }
    }
}
