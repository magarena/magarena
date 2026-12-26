package magic.model.action;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;

/** Sets the player chosen as the permanent enters the battlefield. */
public class ChangeChosenPlayerAction extends MagicAction {

    private final MagicPermanent permanent;
    private final MagicPlayer player;
    private MagicPlayer oldPlayer;

    public ChangeChosenPlayerAction(final MagicPermanent permanent, final MagicPlayer player) {
        this.permanent = permanent;
        this.player = player;
    }

    @Override
    public void doAction(final MagicGame game) {
        oldPlayer = permanent.getChosenPlayer();
        permanent.setChosenPlayer(player);
    }

    @Override
    public void undoAction(final MagicGame game) {
        permanent.setChosenPlayer(oldPlayer);
    }
}
