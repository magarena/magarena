package magic.model.mstatic;

import magic.model.MagicAmount;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;

/** Changes how many cards some players can keep at the end of their turn. */
public class MaxHandSizeStatic extends MagicStatic {

    public enum Who {
        You,
        Opponents,
        Everyone,
        ChosenPlayer;

        private boolean accept(final MagicPermanent source, final MagicPlayer player) {
            switch (this) {
                case You:
                    return source.isController(player);
                case Opponents:
                    return source.isOpponent(player);
                case ChosenPlayer:
                    return player == source.getChosenPlayer();
                default:
                    return true;
            }
        }
    }

    public enum Change {
        None,
        Set,
        Reduce,
        Increase
    }

    private final Who who;
    private final Change change;
    private final MagicAmount amount;

    /** The amount is not used if there is no maximum. */
    public MaxHandSizeStatic(final Who aWho, final Change aChange, final MagicAmount aAmount) {
        super(MagicLayer.Player);
        who = aWho;
        change = aChange;
        amount = aAmount;
    }

    @Override
    public void modPlayer(final MagicPermanent source, final MagicPlayer player) {
        if (!who.accept(source, player)) {
            return;
        }
        switch (change) {
            case None:
                player.noMaxHandSize();
                break;
            case Set:
                player.setMaxHandSize(getAmount(source));
                break;
            case Reduce:
                player.reduceMaxHandSize(getAmount(source));
                break;
            case Increase:
                player.increaseMaxHandSize(getAmount(source));
                break;
        }
    }

    private int getAmount(final MagicPermanent source) {
        return amount.getPositiveAmount(source, source.getController());
    }
}
