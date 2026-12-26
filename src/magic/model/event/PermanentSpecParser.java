package magic.model.event;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

import magic.exception.ScriptParseException;
import magic.model.ARG;
import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;
import magic.model.MagicColor;
import magic.model.MagicPermanent;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.RuleMatch;
import magic.model.action.BecomesAction;
import magic.model.mstatic.MagicStatic;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

public class PermanentSpecParser {
    public final int[] pt;
    /** null if there is no change, empty for colorless */
    public final Set<MagicColor> colors;
    public final Set<MagicSubType > subTypes;
    public final Set<MagicType> types;
    public final MagicAbilityList abilities;
    public final boolean duration;
    public final boolean additionTo;
    private final boolean losesAbilities;
    private final boolean losesTypes;

    private static final String IN_ADDITION_TEXT = " in addition to (its|their) other (types|colors|creature types|land types|colors and types)";

    private static final String STILL_TEXT = "((\\.)? It's| that's|\\. They're| that are) still (an? )?[a-z]+";

    public static final String BECOMES = " (become(s)?( a| an)?(?<legendary> legendary)?( )?" + ARG.BASE_PT + "? (?<all>.*?)|has|have)(( with)? base power and toughness " + ARG.BASE_PT2 + ")?( (with|and gains) (?<ability>.*?))?";

    public static final String STILL = "(?<additionTo>" + STILL_TEXT + ")?";

    public static final String ADDITIONTO = "(?<additionTo>" + IN_ADDITION_TEXT + ")";

    /** the colors, subtypes and types of "is a [kind] in addition to its other types" */
    public static final String KIND = "(?<kind>[^.\"]+?)";

    /** what some permanents are because of a static ability, see {@link #ofStatic} */
    public static final String IS = "(?<lose> loses? all abilities and)? ((is|are)( an?)?( " + ARG.BASE_PT + ")? (?<all>[^.\"]+?)|has|have)(( with)? base power and toughness " + ARG.BASE_PT2 + ")?( (with|and has|and have) (?<ability>.+?))?(?<additionTo>" + IN_ADDITION_TEXT + "|" + STILL_TEXT + ")?" +
        "(?<lose2>,? and (it )?loses all (other )?abilities(?<loseTypes>, card types, and creature types)?)?";

    public static final String DURATION = "(?<duration> until end of turn)?";

    private static final String EVERY_BASIC_LAND = "every basic land type";

    public PermanentSpecParser(final RuleMatch matcher) {
        this(matcher, matcher.group("legendary") != null, matcher.group("duration") != null, false, false);
    }

    private PermanentSpecParser(
        final RuleMatch matcher,
        final boolean isLegendary,
        final boolean aDuration,
        final boolean aLosesAbilities,
        final boolean aLosesTypes
    ) {
        this(
            matcher.group("pt") != null ? matcher.group("pt") : matcher.group("pt2"),
            matcher.group("all"),
            isLegendary,
            matcher.group("ability") == null ? null : matcher.createAbilities(matcher.group("ability")),
            aDuration,
            matcher.group("additionTo") != null,
            aLosesAbilities,
            aLosesTypes
        );
    }

    /** Only the colors, subtypes and types, such as "black Zombie", from then on. */
    public PermanentSpecParser(final String kind, final boolean aAdditionTo) {
        this(null, kind, false, null, MagicStatic.Forever, aAdditionTo, false, false);
    }

    private PermanentSpecParser(
        final String aPt,
        final String kind,
        final boolean isLegendary,
        final MagicAbilityList aAbilities,
        final boolean aDuration,
        final boolean aAdditionTo,
        final boolean aLosesAbilities,
        final boolean aLosesTypes
    ) {
        final boolean isEveryBasicLand = EVERY_BASIC_LAND.equalsIgnoreCase(kind);
        final List<String> tokens = split(isEveryBasicLand ? null : kind);
        pt = parsePT(aPt);
        colors = prefixColors(tokens);
        subTypes = isEveryBasicLand ? MagicSubType.ALL_BASIC_LANDS : MagicSubType.prefixSubTypes(tokens);
        types = MagicType.prefixTypes(tokens);
        if (isLegendary) {
            types.add(MagicType.Legendary);
        }
        checkEmpty(tokens);
        abilities = aAbilities;
        duration = aDuration;
        additionTo = aAdditionTo;
        losesAbilities = aLosesAbilities;
        losesTypes = aLosesTypes;
    }

    /** For text that matches {@link #IS}. */
    public static PermanentSpecParser ofStatic(final RuleMatch matcher) {
        return new PermanentSpecParser(
            matcher,
            false,
            MagicStatic.Forever,
            matcher.group("lose") != null || matcher.group("lose2") != null || matcher.group("loseTypes") != null,
            matcher.group("loseTypes") != null
        );
    }

    private static int[] parsePT(final String text) {
        if (text == null) {
            return null;
        }
        final String[] pt = text.split("/");
        return new int[]{Integer.parseInt(pt[0]), Integer.parseInt(pt[1])};
    }

    private static List<String> split(final String kind) {
        return kind == null ? new LinkedList<>() : new LinkedList<>(Arrays.asList(kind.split(", and |, | and | ")));
    }

    private static Set<MagicColor> prefixColors(final List<String> tokens) {
        if (!tokens.isEmpty() && tokens.get(0).equalsIgnoreCase("colorless")) {
            tokens.remove(0);
            return Collections.emptySet();
        }
        final Set<MagicColor> named = MagicColor.prefixColors(tokens);
        return named.isEmpty() ? null : named;
    }

    private static void checkEmpty(final List<String> tokens) {
        if (!tokens.isEmpty()) {
            throw new RuntimeException("unmatched becomes specification " + tokens);
        }
    }

    /** Such as "Plains" or "Forest land", which replace other types and abilities. */
    private boolean isOnlyBasicLand() {
        return !additionTo && !losesAbilities && pt == null && abilities == null &&
            (types.isEmpty() || isOnlyLand()) && !subTypes.isEmpty() && MagicSubType.ALL_BASIC_LANDS.containsAll(subTypes);
    }

    /** Such as "Treefolk", which replaces other creature types. */
    private boolean isOnlyCreatureType() {
        return !additionTo && types.isEmpty() && !subTypes.isEmpty() && MagicSubType.ALL_CREATURES.containsAll(subTypes);
    }

    private boolean isOnlyLand() {
        return types.equals(Collections.singleton(MagicType.Land));
    }

    /** For as long as they are affected by the card. */
    public void addStatics(final MagicAbilityStore card, final MagicTargetFilter<MagicPermanent> affected) {
        final boolean isBasicLand = isOnlyBasicLand();
        final boolean isReplacing = losesTypes || isOnlyCreatureType();
        if (!additionTo && !isBasicLand && !isReplacing && !(types.isEmpty() && subTypes.isEmpty())) {
            throw new ScriptParseException("unsupported loss of other types");
        }
        if (pt != null) {
            card.add(MagicStatic.genPTSetStatic(affected, pt[0], pt[1]));
        }
        if (colors != null) {
            int flags = 0;
            for (final MagicColor color : colors) {
                flags |= color.getMask();
            }
            card.add(MagicStatic.genColorStatic(affected, flags, additionTo));
        }
        if (isBasicLand) {
            card.add(MagicStatic.genBasicLandStatic(affected, subTypes, isOnlyLand(), MagicStatic.Forever));
            return;
        }
        if (isReplacing) {
            card.add(MagicStatic.genReplaceTypesStatic(affected, types, subTypes));
        } else if (!types.isEmpty()) {
            int flags = 0;
            for (final MagicType type : types) {
                flags |= type.getMask();
            }
            card.add(MagicStatic.genTypeStatic(affected, flags));
        }
        if (!isReplacing && !subTypes.isEmpty()) {
            card.add(MagicStatic.genSTStatic(affected, subTypes));
        }
        if (losesAbilities) {
            card.add(MagicStatic.genLoseAbilitiesStatic(affected, abilities));
        } else if (abilities != null) {
            card.add(MagicStatic.genABStatic(affected, abilities));
        }
    }

    public BecomesAction getAction(final MagicPermanent permanent) {
        if (isOnlyBasicLand()) {
            return new BecomesAction(permanent, colors, MagicStatic.genBasicLandStatic(MagicTargetFilterFactory.NONE, subTypes, isOnlyLand(), duration), duration);
        }
        return new BecomesAction(permanent, pt, colors, subTypes, types, abilities, duration, additionTo);
    }
}
