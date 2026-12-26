package magic.model.event;

import magic.model.MagicCopyable;
import magic.model.MagicManaCost;
import magic.model.MagicMessage;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicTarget;

/** An effect that happens unless another player pays, who is the one that is asked. */
public class MagicUnlessPaidEvent extends MagicSourceEvent {

    private final boolean isOpponent;

    /** @param aIsOpponent the opponent pays, otherwise it is the player that RN is or is controlled by */
    MagicUnlessPaidEvent(final MagicSourceEvent penalty, final MagicManaCost cost, final boolean aIsOpponent) {
        super(
            penalty.getParsed(),
            MagicCondition.NONE,
            (source, player, ref) -> new MagicMayChoice(
                MagicMessage.replaceName(
                    "Pay " + cost.getText() + "? If you don't, " + forPayer(penalty), source, player, ref
                ),
                new MagicMayChoice.Cost() {
                    @Override
                    public MagicEvent apply(final MagicSource it, final MagicPlayer payer) {
                        return new MagicPayManaCostEvent(it, payer, cost);
                    }
                },
                MagicChoice.NONE
            ),
            (game, event) -> {
                if (!event.payCost(game)) {
                    game.addEvent(penalty.getEvent(event.getSource(), event.getSource().getController(), event.getRef()));
                }
            },
            "PN may$ pay " + cost.getText() + ". If PN doesn't, " + forPayer(penalty) + "."
        );
        isOpponent = aIsOpponent;
    }

    /** PN is the one who pays, and not the "you" of the penalty */
    private static String forPayer(final MagicSourceEvent penalty) {
        return penalty.getText()
            .replace("$", "")
            .replaceFirst("\\.$", "")
            .replaceFirst("^Each ", "each ")
            .replaceAll("\\bPN\\b", "SN's controller");
    }

    @Override
    public MagicEvent getEvent(final MagicSource source, final MagicPlayer player, final MagicCopyable ref) {
        return super.getEvent(source, isOpponent ? player.getOpponent() : ((MagicTarget)ref).getController(), ref);
    }
}
