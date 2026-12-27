package magic.ui.widget.duel.choice;

import java.util.Collections;

import javax.swing.SwingUtilities;

import magic.model.MagicCardList;
import magic.model.MagicSource;
import magic.ui.ScreenController;
import magic.ui.screen.duel.game.SwingGameController;

@SuppressWarnings("serial")
public class MulliganChoicePanel extends MayChoicePanel {

    private final boolean isLastMulligan;

    public MulliganChoicePanel(final SwingGameController controller, final MagicSource source, final String message, final MagicCardList hand, final int mulligans) {
        super(controller, source, message);
        // no choice is offered when only one card would be left
        isLastMulligan = hand.size() - mulligans <= 2;
        SwingUtilities.invokeLater(() -> showMulliganScreen(hand));
    }

    private void showMulliganScreen(final MagicCardList hand) {
        Collections.sort(hand);
        ScreenController.showMulliganScreen(MulliganChoicePanel.this, hand);
    }

    /** Is true if the player has to keep the next hand. */
    public boolean isLastMulligan() {
        return isLastMulligan;
    }

    public void doMulliganAction(final boolean takeMulligan) {
        setYesClicked(takeMulligan);
        getGameController().actionClicked();
    }

}
