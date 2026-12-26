package magic.model.event;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

import magic.model.MagicAbilityList;
import magic.model.MagicColor;
import magic.model.MagicPermanent;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.RuleMatch;
import magic.model.action.BecomesAction;
import magic.model.mstatic.MagicStatic;

public class PermanentSpecParser {
    public final int[] pt;
    /** null if there is no change, empty for colorless */
    public final Set<MagicColor> colors;
    public final Set<MagicSubType > subTypes;
    public final Set<MagicType> types;
    public final MagicAbilityList abilities;
    public final boolean duration;
    public final boolean additionTo;

    public static final String BECOMES = " (become(s)?( a| an)?(?<legendary> legendary)?( )?(?<pt>[0-9]+/[0-9]+)? (?<all>.*?)|has|have)(( with)? base power and toughness (?<pt2>[0-9]+/[0-9]+))?( (with|and gains) (?<ability>.*?))?";

    public static final String STILL = "(?<additionTo>((\\.)? It's| that's|\\. They're| that are) still [^\\.]*)?";

    public static final String ADDITIONTO = "(?<additionTo> in addition to its other (types|colors|creature types|colors and types))";

    public static final String DURATION = "(?<duration> until end of turn)?";

    public PermanentSpecParser(final RuleMatch matcher) {
        final String ptStr = matcher.group("pt") != null ? matcher.group("pt") :
                             matcher.group("pt2") != null ? matcher.group("pt2") :
                             null;
        final String[] ptTok = ptStr == null ? null : ptStr.split("/");
        pt = ptTok == null ? null : new int[]{Integer.parseInt(ptTok[0]), Integer.parseInt(ptTok[1])};

        final List<String> tokens = split(matcher.group("all"));
        colors = prefixColors(tokens);
        subTypes = MagicSubType.prefixSubTypes(tokens);
        types = MagicType.prefixTypes(tokens);
        if (matcher.group("legendary") != null) {
            types.add(MagicType.Legendary);
        }

        checkEmpty(tokens);

        abilities = matcher.group("ability") == null ? null :
            matcher.createAbilities(matcher.group("ability"));

        duration = matcher.group("duration") != null;
        additionTo = matcher.group("additionTo") != null;
    }

    /** Only the colors, subtypes and types, such as "black Zombie", from then on. */
    public PermanentSpecParser(final String kind, final boolean aAdditionTo) {
        final List<String> tokens = split(kind);
        pt = null;
        colors = prefixColors(tokens);
        subTypes = MagicSubType.prefixSubTypes(tokens);
        types = MagicType.prefixTypes(tokens);
        checkEmpty(tokens);
        abilities = null;
        duration = MagicStatic.Forever;
        additionTo = aAdditionTo;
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

    public BecomesAction getAction(final MagicPermanent permanent) {
        return new BecomesAction(permanent, pt, colors, subTypes, types, abilities, duration, additionTo);
    }
}
