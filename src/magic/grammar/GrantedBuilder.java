package magic.grammar;

import java.util.ArrayList;
import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;

/** Builds lists of abilities that are granted to something by another ability, effect or emblem. */
final class GrantedBuilder {

    private static final EarleyParser PARSER = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.GRANTED);

    private GrantedBuilder() {}

    /** For text such as "flying and lifelink". Throws ScriptParseException if there are no such abilities. */
    static MagicAbilityList buildOrThrow(final String text) {
        final MagicAbilityList list = new MagicAbilityList();
        addAll(text, list);
        return list;
    }

    private static void addAll(final String text, final MagicAbilityStore store) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() != 1) {
            throw new ScriptParseException((trees.isEmpty() ? "unknown" : "ambiguous") + " abilities \"" + text + "\"");
        }
        final ParseTree granted = trees.get(0);
        if (granted.child("abilities") != null) {
            addAll(granted.child("abilities"), store);
        } else {
            addLimitation(granted.child("limitation"), store);
        }
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    /**
     * The abilities that permanents have, in the same order as in the text. Throws ScriptParseException for
     * "SN gets +1/+1", as permanents only use the static abilities of their card, so this would have no effect.
     */
    static MagicAbilityList build(final ParseTree abilities) {
        final MagicAbilityList list = new MagicAbilityList();
        addAll(abilities, list);
        if (list.hasStatics()) {
            throw new ScriptParseException("permanents can not be given the static ability in \"" + abilities.getText() + "\"");
        }
        return list;
    }

    private static void addAll(final ParseTree abilities, final MagicAbilityStore store) {
        final List<ParseTree> inOrder = new ArrayList<>();
        for (ParseTree tree = abilities; tree != null; tree = tree.child("abilities")) {
            inOrder.add(0, tree.child("last"));
        }
        for (final ParseTree ability : inOrder) {
            add(ability, store);
        }
    }

    /** The captures are the arguments of the ability. */
    static void addLimitation(final ParseTree limitation, final MagicAbilityStore store) {
        ((MagicAbility)limitation.getLabel()).addAbility(store, limitation);
    }

    private static void add(final ParseTree given, final MagicAbilityStore store) {
        if (given.child("keyword") != null) {
            KeywordBuilder.add(given.child("keyword"), store);
            if (given.child("keyword2") != null) {
                KeywordBuilder.add(given.child("keyword2"), store);
            }
        } else if (given.child("quoted") != null) {
            final String quoted = given.capture("quoted");
            add(MagicAbility.renameThis(quoted.substring(1, quoted.length() - 1).trim()), store);
        } else {
            // a limitation without "have" is not wrapped in an ability
            addLimitation(given.child("limitation") != null ? given.child("limitation") : given, store);
        }
    }

    /** For a single ability by itself or in quotes. Throws ScriptParseException if there is none. */
    static void add(final String text, final MagicAbilityStore store) {
        if (!AbilityGrammar.addAbility(store, text)) {
            // can also be the same as without quotes, as in "can't block"
            addAll(text, store);
        }
    }
}
