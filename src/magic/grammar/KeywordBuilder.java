package magic.grammar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;

/** Builds the abilities that keywords stand for. */
final class KeywordBuilder {

    private static final String CYCLING = "cycling";

    private KeywordBuilder() {}

    static void build(final ParseTree keywords, final MagicAbilityStore store) {
        for (final ParseTree keyword : inOrder(keywords)) {
            add(keyword, store);
        }
    }

    /** the keywords in the same order as in the text */
    static List<ParseTree> inOrder(final ParseTree keywords) {
        if (keywords.child("only") != null) {
            return Collections.singletonList(keywords.child("only"));
        }
        final List<ParseTree> inOrder = new ArrayList<>();
        for (ParseTree list = keywords.child("list"); list != null; list = list.child("list")) {
            inOrder.add(0, list.child("last"));
        }
        return inOrder;
    }

    static void add(final ParseTree keyword, final MagicAbilityStore store) {
        final MagicAbility ability = (MagicAbility)keyword.getLabel();
        final String typeCycling = keyword.capture("typecycling");
        if (typeCycling == null) {
            // the captures are the arguments of the ability
            ability.addAbility(store, keyword);
        } else {
            // the type is the first part of a word in "Forestcycling"
            ability.addAbility(store, new Arguments(keyword.getText())
                .with("wordrun", typeCycling.substring(0, typeCycling.length() - CYCLING.length()))
                .with("cost", keyword.capture("cost"))
            );
        }
    }
}
