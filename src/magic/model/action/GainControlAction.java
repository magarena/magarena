package magic.model.action;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.ValueHash;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicStatic;

public class GainControlAction extends MagicAction {

    private final MagicPlayer player;
    private final MagicPermanent permanent;
    private final boolean duration;

    public GainControlAction(final MagicPlayer player,final MagicPermanent permanent) {
        this(player,permanent,MagicStatic.Forever);
    }

    public GainControlAction(final MagicPlayer player,final MagicPermanent permanent,final boolean duration) {
        this.player = player;
        this.permanent = permanent;
        this.duration = duration;
    }

    /** Keeps only what it depends on, which is what the id is made of. */
    private static MagicStatic controlledBy(final int playerIndex, final boolean duration) {
        return new MagicStatic(MagicLayer.Control, duration) {
            @Override
            public int hashCode() {
                return ValueHash.of(this, isUntilEOT(), playerIndex);
            }
            @Override
            public MagicPlayer getController(final MagicPermanent source, final MagicPermanent permanent, final MagicPlayer controller) {
                return controller.getGame().getPlayer(playerIndex);
            }
        };
    }

    @Override
    public void doAction(final MagicGame game) {
        game.doAction(new AddStaticAction(permanent, controlledBy(player.getIndex(), duration)));
    }

    @Override
    public void undoAction(final MagicGame game) {
    }

    @Override
    public String toString() {
        return super.toString() + " (" + player + "," + permanent + ')';
    }
}
