package magic.model.action;

import magic.model.MagicCard;
import magic.model.MagicCardList;
import magic.model.MagicGame;
import magic.model.MagicPlayer;

public class ShuffleLibraryAction extends MagicAction {

    private MagicCardList oldLibrary;
    private MagicPlayer player;
    private int[] oldSeenBy;

    public ShuffleLibraryAction(final MagicPlayer aPlayer) {
        player = aPlayer;
    }

    @Override
    public void doAction(final MagicGame game) {
        oldLibrary=new MagicCardList(player.getLibrary());
        player.getLibrary().shuffle();
        // nobody knows where they are now
        oldSeenBy = oldLibrary.stream().mapToInt(MagicCard::getSeenBy).toArray();
        oldLibrary.forEach(card -> card.setSeenBy(0));
    }

    @Override
    public void undoAction(final MagicGame game) {
        player.getLibrary().setCards(oldLibrary);
        for (int i = 0; i < oldSeenBy.length; i++) {
            oldLibrary.get(i).setSeenBy(oldSeenBy[i]);
        }
    }
}
