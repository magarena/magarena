package magic.grammar;

import java.util.List;
import java.util.function.Function;

import magic.data.EnglishToInt;
import magic.exception.ScriptParseException;
import magic.model.MagicAmount;
import magic.model.MagicAmountFactory;
import magic.model.MagicColor;
import magic.model.MagicCounterType;

/** Builds the amounts that are described by {@link AmountGrammar}. */
final class AmountBuilder {

    /** Those that have parts, the others are labelled with the amount itself. */
    enum Kind {
        Number(t -> MagicAmountFactory.Constant(EnglishToInt.convert(t.capture("number")))),
        Group(t -> group(t.capture("group"), t)),
        Counters(t -> MagicAmountFactory.CounterOnSource(CommonRules.counterType(t))),
        Experience(t -> MagicAmountFactory.CountersOnController(MagicCounterType.Experience)),
        Devotion(t -> MagicAmountFactory.Devotion(MagicColor.getColor(t.capture("color")))),
        Players(t -> MagicAmountFactory.Constant(2)),
        TimesKicked(t -> {
            throw new ScriptParseException("unknown amount \"" + t.getText() + "\"");
        });

        private final Function<ParseTree, MagicAmount> builder;

        Kind(final Function<ParseTree, MagicAmount> aBuilder) {
            builder = aBuilder;
        }
    }

    private static final EarleyParser PARSER = new EarleyParser(AbilityGrammar.getGrammar(), AmountGrammar.START);

    private AmountBuilder() {}

    private static MagicAmount group(final String text, final ParseTree tree) {
        switch (text.toLowerCase()) {
            case "card in your hand":
            case "cards in your hand":
                return MagicAmountFactory.CardsInHand;
            case "card in your graveyard":
            case "cards in your graveyard":
                return MagicAmountFactory.CardsInGraveyard;
            case "card in all graveyards":
            case "cards in all graveyards":
                return MagicAmountFactory.CardsInAllGraveyards;
            default:
                return MagicAmountFactory.FromFilter(tree.targets(text));
        }
    }

    /** One if there is no text. Throws ScriptParseException if the text is not an amount, or is ambiguous. */
    static MagicAmount buildOrThrow(final String text) {
        if (text == null || text.isEmpty()) {
            return MagicAmountFactory.One;
        }
        final List<ParseTree> trees = ReferenceResolver.resolve(parse(text));
        if (trees.size() != 1) {
            throw new ScriptParseException((trees.isEmpty() ? "unknown" : "ambiguous") + " amount \"" + text + "\"");
        }
        final ParseTree amount = trees.get(0).child("is");
        return amount.getLabel() instanceof MagicAmount constant ?
            constant :
            ((Kind)amount.getLabel()).builder.apply(amount);
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }
}
