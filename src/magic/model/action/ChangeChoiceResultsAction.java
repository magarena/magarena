package magic.model.action;

import magic.model.MagicGame;
import magic.model.stack.MagicItemOnStack;

public class ChangeChoiceResultsAction extends MagicAction {

    private final MagicItemOnStack itemOnStack;
    private final Object[] newResults;
    private Object[] oldResults;

    public ChangeChoiceResultsAction(final MagicItemOnStack aItemOnStack, final Object[] aResults) {
        itemOnStack = aItemOnStack;
        newResults = aResults;
    }

    @Override
    public void doAction(final MagicGame game) {
        oldResults = itemOnStack.getChoiceResults();
        itemOnStack.setChoiceResults(newResults);
    }

    @Override
    public void undoAction(final MagicGame game) {
        itemOnStack.setChoiceResults(oldResults);
    }
}
