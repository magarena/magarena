package magic.model.phase;

import magic.model.MagicGame;
import magic.model.action.StackResolveAction;
import magic.model.event.MagicPriorityEvent;
import magic.ui.MagicSound;

public abstract class MagicPhase {

    private final MagicPhaseType type;

    protected abstract void executeBeginStep(final MagicGame game);

    MagicPhase(final MagicPhaseType type) {
        this.type=type;
    }

    public final MagicPhaseType getType() {
        return type;
    }

    /**
     * Has to set the number of passes to 0 if it changes something that update uses. Otherwise the update after it is skipped
     * when both players have passed, and the next phase begins with a game that is not up to date.
     */
    void executeEndOfPhase(final MagicGame game) {}

    public void executePhase(final MagicGame game) {
        // a pass changes nothing, the update before the player got priority is still good
        final boolean needsUpdate = game.getPriorityPassedCount() == 0;
        switch (game.getStep()) {
            case Begin:
                executeBeginStep(game);
                // else the next step updates the game before anything else happens
                if (game.hasNextEvent()) {
                    game.update();
                }
                break;
            case ActivePlayer:
                if (needsUpdate) {
                    game.update();
                }
                game.checkStatePutTriggers();
                game.addEvent(new MagicPriorityEvent(game.getTurnPlayer()));
                break;
            case OtherPlayer:
                if (needsUpdate) {
                    game.update();
                }
                game.checkStatePutTriggers();
                game.addEvent(new MagicPriorityEvent(game.getTurnPlayer().getOpponent()));
                break;
            case Resolve:
                game.setPriorityPassedCount(0);
                // Stack can be empty at this point, for instance by a counter unless event.
                if (!game.getStack().isEmpty()) {
                    game.doAction(new StackResolveAction());
                    game.playSound(MagicSound.RESOLVE);
                }
                game.setStep(MagicStep.ActivePlayer);
                break;
            case NextPhase:
                executeEndOfPhase(game);
                if (game.getPriorityPassedCount() == 0) {
                    game.update();
                }
                game.nextPhase();
                break;
        }
    }
}
