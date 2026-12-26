package magic.model.action;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;

/** The attacker becomes blocked once, by all of the blockers together, so that its triggers see all of them. */
public class SetBlockerAction extends MagicAction {

    private final MagicPermanent attacker;
    private final List<MagicPermanent> blockers;
    private final List<MagicPermanent> added = new ArrayList<>();

    public SetBlockerAction(final MagicPermanent attacker,final MagicPermanent... blockers) {
        this(attacker, Arrays.asList(blockers));
    }

    SetBlockerAction(final MagicPermanent attacker,final List<MagicPermanent> blockers) {
        this.attacker=attacker;
        this.blockers=blockers;
    }

    @Override
    public boolean isLegal(final MagicGame game) {
        return attacker.isValid() && blockers.stream().anyMatch(MagicPermanent::isValid);
    }

    @Override
    public void doAction(final MagicGame game) {
        for (final MagicPermanent blocker : blockers) {
            if (blocker.isValid()) {
                attacker.addBlockingCreature(blocker);
                blocker.setBlockedCreature(attacker);
                blocker.setState(MagicPermanentState.Blocking);
                added.add(blocker);
            }
        }
        if (!attacker.hasState(MagicPermanentState.Blocked)) {
            game.doAction(ChangeStateAction.Set(attacker, MagicPermanentState.Blocked));
        }
    }

    @Override
    public void undoAction(final MagicGame game) {
        for (final MagicPermanent blocker : added) {
            attacker.removeBlockingCreature(blocker);
            blocker.setBlockedCreature(MagicPermanent.NONE);
            blocker.clearState(MagicPermanentState.Blocking);
        }
        added.clear();
    }
}
