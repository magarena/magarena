package magic.model.action;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.mstatic.MagicStatic;

public class AddStaticAction extends MagicAction {

    private final MagicPermanent permanent;
    private final MagicStatic mstatic;
    private final boolean force;
    private final MagicPermanent chosen;

    private AddStaticAction(final MagicPermanent aPermanent, final MagicStatic aStatic, final boolean aForce, final MagicPermanent aChosen) {
        permanent = aPermanent;
        mstatic = aStatic;
        force = aForce;
        chosen = aChosen;
    }

    /** Only for the chosen permanent. The static can not keep it, nor its id, as that is not the same in equal games. */
    public AddStaticAction(final MagicPermanent aPermanent, final MagicPermanent aChosen, final MagicStatic aStatic) {
        this(aPermanent, aStatic, false, aChosen);
    }

    public AddStaticAction(final MagicPermanent aPermanent, final MagicStatic aStatic) {
        this(aPermanent, aStatic, false, MagicPermanent.NONE);
    }

    public AddStaticAction(final MagicStatic aStatic) {
        this(MagicPermanent.NONE, aStatic);
    }

    public static AddStaticAction Force(final MagicPermanent aPermanent,final MagicStatic aStatic) {
        return new AddStaticAction(aPermanent, aStatic, true, MagicPermanent.NONE);
    }

    @Override
    public boolean isLegal(final MagicGame game) {
        // what is for a permanent is removed when it leaves, so not added after that
        return (permanent == MagicPermanent.NONE || permanent.isValid() || force) &&
            (chosen == MagicPermanent.NONE || chosen.isValid());
    }

    @Override
    public void doAction(final MagicGame game) {
        game.addStatic(permanent, mstatic, chosen);
        game.setStateCheckRequired();
    }

    @Override
    public void undoAction(final MagicGame game) {
        game.removeStatic(permanent, mstatic);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName()+" ("+permanent+','+mstatic+')';
    }
}
