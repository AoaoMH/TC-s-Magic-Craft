package tc.magiccraft.core.progression;

/**
 * Holds the currently loaded server-side talent tree definition.
 */
public final class TalentTreeManager {
    private static volatile TalentTree current = TalentTree.EMPTY;

    private TalentTreeManager() {
    }

    public static TalentTree current() {
        return current;
    }

    public static void setCurrent(TalentTree tree) {
        current = tree != null ? tree : TalentTree.EMPTY;
    }
}
