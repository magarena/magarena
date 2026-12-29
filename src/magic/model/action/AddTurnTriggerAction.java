package magic.model.action;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.trigger.CantBlockTrigger;
import magic.model.trigger.MagicTrigger;

public class AddTurnTriggerAction extends MagicAction {

    private final MagicPermanent permanent;
    private final MagicTrigger<?> trigger;
    private final MagicPermanent chosen;

    /** Only about the chosen permanent. The trigger can not keep it, nor its id, as that is not the same in equal games. */
    public AddTurnTriggerAction(final MagicPermanent aPermanent,final MagicPermanent aChosen,final CantBlockTrigger aTrigger) {
        this(aPermanent, aTrigger, aChosen);
    }

    private AddTurnTriggerAction(final MagicPermanent aPermanent,final MagicTrigger<?> aTrigger,final MagicPermanent aChosen) {
        permanent = aPermanent;
        trigger = aTrigger;
        chosen = aChosen;
    }

    public AddTurnTriggerAction(final MagicPermanent aPermanent,final MagicTrigger<?> aTrigger) {
        this(aPermanent, aTrigger, MagicPermanent.NONE);
    }

    public AddTurnTriggerAction(final MagicTrigger<?> trigger) {
        this(MagicPermanent.NONE, trigger);
    }

    @Override
    public boolean isLegal(final MagicGame game) {
        // what is about a permanent is removed when it leaves, so not added after that
        return (permanent == MagicPermanent.NONE || permanent.isValid()) &&
            (chosen == MagicPermanent.NONE || chosen.isValid());
    }

    @Override
    public void doAction(final MagicGame game) {
        game.addTurnTrigger(permanent, trigger, chosen);
    }

    @Override
    public void undoAction(final MagicGame game) {
        game.removeTrigger(permanent, trigger);
    }
}
