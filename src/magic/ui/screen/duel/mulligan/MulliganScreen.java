package magic.ui.screen.duel.mulligan;

import java.awt.event.KeyEvent;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import magic.data.MagicIcon;
import magic.model.MagicCardDefinition;
import magic.model.MagicCardList;
import magic.translate.MText;
import magic.ui.ScreenController;
import magic.ui.WikiPage;
import magic.ui.helpers.KeyEventAction;
import magic.ui.screen.HandCanvasLayeredPane;
import magic.ui.screen.HandCanvasOptionsPanel;
import magic.ui.screen.HandCanvasScreen;
import magic.ui.screen.widget.PlainMenuButton;
import magic.ui.widget.cards.canvas.CardImageOverlay;
import magic.ui.widget.cards.canvas.CardsCanvas;
import magic.ui.widget.cards.canvas.CardsCanvas.LayoutMode;
import magic.ui.widget.cards.canvas.ICardsCanvasListener;
import magic.ui.widget.duel.choice.MulliganChoicePanel;

@SuppressWarnings("serial")
public class MulliganScreen extends HandCanvasScreen
    implements ICardsCanvasListener {

    // translatable string
    private static final String _S1 = "London Mulligan";
    private static final String _S2 = "Close";
    private static final String _S3 = "Play this hand";
    private static final String _S5 = "Returns this hand to your library then draws a new full hand.<br>When you keep a hand, you put one card from it on the bottom of your library for each mulligan taken.";

    private volatile static boolean isActive = false;

    private MulliganChoicePanel choicePanel;

    public MulliganScreen(final MulliganChoicePanel choicePanel, final MagicCardList hand) {
        super(MText.get(_S1));
        this.choicePanel = choicePanel;
        isActive = true;
        layeredPane = new HandCanvasLayeredPane(getScreenContent(hand), flashOverlay);
        setMainContent(layeredPane);
        optionsPanel = new HandCanvasOptionsPanel(this);
        setHeaderContent(new HeaderPanel(choicePanel.getGameController().getGame()));
        setHeaderOptions(optionsPanel);
        setLeftFooter(PlainMenuButton.build(this::doCancel, MText.get(_S2)));
        setRightFooter(PlainMenuButton.build(this::doNextAction, MText.get(_S3)));
        addToFooter(PlainMenuButton.build(this::doMulligan,
                MagicIcon.MULLIGAN, MText.get(_S1), MText.get(_S5))
        );
        setWikiPage(WikiPage.MULLIGAN);
        KeyEventAction.doAction(this, this::doCancel)
                .onFocus(0, KeyEvent.VK_ESCAPE);
    }

    public static boolean isActive() {
        return isActive;
    }

    private JPanel getScreenContent(final MagicCardList hand) {
        cardsCanvas = new CardsCanvas();
        cardsCanvas.setListener(this);
        setCardsLayout();
        cardsCanvas.setAnimationEnabled(true);
        cardsCanvas.setAnimationDelay(50, 20);
        cardsCanvas.setLayoutMode(LayoutMode.SCALE_TO_FIT);
        refreshCardsDisplay(hand);
        return cardsCanvas;
    }

    public void dealNewHand(final MulliganChoicePanel choicePanel, final MagicCardList hand) {
        this.choicePanel = choicePanel;
        refreshCardsDisplay(hand);
    }

    private void refreshCardsDisplay(final MagicCardList hand) {
        // Important: uses Runnable so painting works properly.
        SwingUtilities.invokeLater(() -> cardsCanvas.refresh(hand));
    }

    /**
     * Close screen and set flag so that it is not re-opened should the
     * user subsequently take a mulligan from the main game screen.
     */
    private void doCancel() {
        if (!cardsCanvas.isBusy()) {
            isActive = false;
            ScreenController.closeActiveScreen(false);
        }
    }

    private void doNextAction() {
        if (!cardsCanvas.isBusy()) {
            choicePanel.doMulliganAction(false);
            isActive = false;
            ScreenController.closeActiveScreen(false);
        }
    }

    private void doMulligan() {
        if (!cardsCanvas.isBusy()) {
            // the choice panel is replaced when the new hand is dealt
            final boolean isLastMulligan = choicePanel.isLastMulligan();
            choicePanel.doMulliganAction(true);
            if (isLastMulligan) {
                isActive = false;
                ScreenController.closeActiveScreen(false);
            }
        }
    }

    @Override
    public void cardSelected(MagicCardDefinition aCard) {
        // not applicable
    }

    @Override
    public void cardClicked(int index, MagicCardDefinition card) {
        new CardImageOverlay(card);
    }
}
