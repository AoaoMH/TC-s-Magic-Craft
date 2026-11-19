package tc.magiccraft.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.resources.Identifier;
import tc.magiccraft.core.item.WandBasicAttack;

/** Pure radial geometry for the spell wheel so selection math can be unit-tested without a client. */
public final class SpellWheelLayout {
    public static final int PAGE_SIZE = 12;

    private SpellWheelLayout() {
    }

    public record Point(double x, double y) {
    }

    /** Center position of item {@code index} evenly spaced clockwise starting at 12 o'clock. */
    public static Point itemCenter(int index, int count, double centerX, double centerY, double radius) {
        double angle = centerAngle(index, count);
        return new Point(centerX + Math.cos(angle) * radius, centerY + Math.sin(angle) * radius);
    }

    /** Center angle (radians, 0 at +X, -PI/2 at 12 o'clock) for sector {@code index}. */
    public static double centerAngle(int index, int count) {
        return -Math.PI / 2.0 + (2.0 * Math.PI * index) / Math.max(1, count);
    }

    /**
     * Which slice the pointer is inside, or {@code -1} when inside the center deadzone, outside
     * the wheel, or when there are no spells.
     */
    public static int hoveredIndex(
            double mouseX,
            double mouseY,
            double centerX,
            double centerY,
            int count,
            double innerRadius,
            double outerRadius) {
        if (count <= 0) {
            return -1;
        }
        double dx = mouseX - centerX;
        double dy = mouseY - centerY;
        double dist = Math.hypot(dx, dy);
        if (dist < innerRadius || dist > outerRadius) {
            return -1;
        }
        if (count == 1) {
            return 0;
        }
        double angleFromTop = Math.atan2(dy, dx) + Math.PI / 2.0;
        double fullCircle = 2.0 * Math.PI;
        double normalized = ((angleFromTop % fullCircle) + fullCircle) % fullCircle;
        double sector = fullCircle / count;
        return (int) Math.floor((normalized + sector / 2.0) / sector) % count;
    }

    /** Number of wheel pages required for {@code totalItems} spells. */
    public static int pageCount(int totalItems) {
        return totalItems <= 0 ? 0 : (totalItems + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    /** Clamps a 0-based page index into the valid range for {@code totalItems}. */
    public static int clampPage(int page, int totalItems) {
        int count = pageCount(totalItems);
        return count == 0 ? 0 : Math.clamp(page, 0, count - 1);
    }

    /** Returns the slice of up to {@link #PAGE_SIZE} spells visible on {@code page}. */
    public static <T> List<T> pageSlice(List<T> items, int page) {
        if (items.isEmpty()) {
            return List.of();
        }
        int safePage = clampPage(page, items.size());
        int from = safePage * PAGE_SIZE;
        int to = Math.min(items.size(), from + PAGE_SIZE);
        return List.copyOf(items.subList(from, to));
    }

    /**
     * Entries displayed in the spell wheel: innate wand attack is always listed first so players
     * can bind it to any mouse button or quick-cast hotkey without needing to learn it.
     */
    public static List<Identifier> wheelEntries(List<Identifier> learnedSpells) {
        List<Identifier> entries = new ArrayList<>(learnedSpells.size() + 1);
        entries.add(WandBasicAttack.ID);
        for (Identifier spell : learnedSpells) {
            if (!WandBasicAttack.ID.equals(spell)) {
                entries.add(spell);
            }
        }
        return List.copyOf(entries);
    }
}
