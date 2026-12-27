package magic.model.event;

import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicInteger;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.action.DiscardCardAction;
import magic.model.choice.MagicCardChoice;
import magic.model.choice.MagicRandomCardChoice;
import magic.model.condition.MagicConditionFactory;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicDiscardEvent extends MagicEvent {

    public MagicDiscardEvent(final MagicSource source,final MagicPlayer player, final int amount) {
        this(source, player, amount, false);
    }

    public MagicDiscardEvent(final MagicSource source,final MagicPlayer player) {
        this(source, player, 1);
    }

    public MagicDiscardEvent(final MagicSource source,final int amount) {
        this(source, source.getController(), amount);
    }

    public MagicDiscardEvent(final MagicSource source) {
        this(source, source.getController(), 1);
    }

    public static MagicDiscardEvent Random(final MagicSource source, final MagicPlayer player, final int amount) {
        return new MagicDiscardEvent(source, player, amount, true);
    }

    public static MagicDiscardEvent Random(final MagicSource source, final int amount) {
        return Random(source, source.getController(), amount);
    }

    public static MagicDiscardEvent Random(final MagicSource source, final MagicPlayer player) {
        return Random(source, player, 1);
    }

    public static MagicDiscardEvent Random(final MagicSource source) {
        return Random(source, source.getController(), 1);
    }

    private MagicDiscardEvent(final MagicSource source,final MagicPlayer player,final int amount,final boolean random) {
        super(
            source,
            player,
            random ? new MagicRandomCardChoice(amount) : new MagicCardChoice(amount),
            MagicDefaultTargetPicker.create(),
            new MagicInteger(amount),
            EVENT_ACTION,
            "PN " + genDescription(player,amount),
            // the source is not discarded, if it is also in the hand
            sourceHas(MagicConditionFactory.HandAtLeast(player.getHand().contains(source) ? amount + 1 : amount))
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        event.processChosenCards(game, (final MagicCard card) ->
            game.doAction(new DiscardCardAction(card, event.getSource()))
        );

    private static String genDescription(final MagicPlayer player,final int amount) {
        final int actualAmount = Math.min(amount,player.getHandSize());
        switch (actualAmount) {
            case 0: return "has no cards to discard.";
            case 1: return "discards a card$.";
            default : return "discards RN cards$.";
        }
    }
}
