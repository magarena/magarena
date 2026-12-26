package magic.model.action;

import java.util.ArrayList;
import java.util.List;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.choice.MagicCombatCreature;
import magic.model.choice.MagicDeclareBlockersResult;
import magic.model.trigger.MagicTriggerType;

public class DeclareBlockersAction extends MagicAction {

    private final MagicPlayer player;
    private final MagicDeclareBlockersResult result;

    public DeclareBlockersAction(final MagicPlayer player, final MagicDeclareBlockersResult result) {
        this.player = player;
        this.result = result;
    }

    @Override
    public void doAction(final MagicGame game) {
        for (final MagicCombatCreature[] creatures : result) {
            if (creatures.length>1) {
                final MagicPermanent attacker=creatures[0].permanent;
                final List<MagicPermanent> blockers=new ArrayList<>();
                for (int index=1;index<creatures.length;index++) {
                    blockers.add(creatures[index].permanent);
                }
                game.doAction(new SetBlockerAction(attacker,blockers));
                for (final MagicPermanent blocker : blockers) {
                    game.executeTrigger(MagicTriggerType.WhenBlocks,blocker);
                }
            }
        }

        for (final MagicPermanent permanent : player.getOpponent().getPermanents()) {
            if (permanent.isAttacking() && !permanent.isBlocked()) {
                game.executeTrigger(MagicTriggerType.WhenAttacksUnblocked,permanent);
            }
        }
    }

    @Override
    public void undoAction(final MagicGame game) {
    }
}
