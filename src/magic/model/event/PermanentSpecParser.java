package magic.model.event;

import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

import magic.model.MagicAbilityList;
import magic.model.MagicColor;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.RuleMatch;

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

    public static final String ADDITIONTO = "(?<additionTo> in addition to its other (types|colors|creature types))";

    public static final String DURATION = "(?<duration> until end of turn)?";

    public PermanentSpecParser(final RuleMatch matcher) {
        final String ptStr = matcher.group("pt") != null ? matcher.group("pt") :
                             matcher.group("pt2") != null ? matcher.group("pt2") :
                             null;
        final String[] ptTok = ptStr == null ? null : ptStr.split("/");
        pt = ptTok == null ? null : new int[]{Integer.parseInt(ptTok[0]), Integer.parseInt(ptTok[1])};

        final List<String> tokens = matcher.group("all") == null ?
            new LinkedList<>() :
            new LinkedList<>(Arrays.asList(matcher.group("all").split(", and |, | and | ")));
        final boolean isColorless = !tokens.isEmpty() && tokens.get(0).equalsIgnoreCase("colorless");
        if (isColorless) {
            tokens.remove(0);
        }
        final Set<MagicColor> named = MagicColor.prefixColors(tokens);
        colors = named.isEmpty() && !isColorless ? null : named;
        subTypes = MagicSubType.prefixSubTypes(tokens);
        types = MagicType.prefixTypes(tokens);
        if (matcher.group("legendary") != null) {
            types.add(MagicType.Legendary);
        }

        if (!tokens.isEmpty()) {
            throw new RuntimeException("unmatched becomes specification " + tokens);
        }

        abilities = matcher.group("ability") == null ? null :
            matcher.createAbilities(matcher.group("ability"));

        duration = matcher.group("duration") != null;
        additionTo = matcher.group("additionTo") != null;
    }
}
