package magic.model.choice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import magic.data.GeneralConfig;
import magic.exception.UndoClickedException;
import magic.model.IUIGameController;
import magic.model.MagicGame;
import magic.model.MagicManaCost;
import magic.model.MagicMessage;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.ValueHash;
import magic.model.event.MagicEvent;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicPayLifeEvent;
import magic.model.event.MagicPayManaCostEvent;

public class MagicMayChoice extends MagicChoice {

    // translatable UI text (prefix with _S).
    private static final String _S1 = "Proceed with \"may\" action?";

    private final MagicChoice[] choices;
    private final MagicTargetChoice targetChoice;
    private final int manaChoiceResultIndex;
    private final int targetChoiceResultIndex;
    private final Cost cost; // may be null

    /** Has the same hash code each time that it is made with the same values. A function does not, so it can not be one. */
    public abstract static class Cost {
        public abstract MagicEvent getEvent(final MagicSource source, final MagicPlayer player);

        @Override
        public final int hashCode() {
            return ValueHash.of(this);
        }
    }

    public static Cost payMana(final MagicManaCost cost) {
        return new Cost() {
            @Override
            public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
                return new MagicPayManaCostEvent(source, player, cost);
            }
        };
    }

    /** Nothing to choose, but it is only an option if the cost can be paid. */
    public static MagicChoice satisfied(final Cost cost) {
        return new MagicChoice("satisfied") {
            @Override
            public Collection<Object> getArtificialOptions(final MagicGame game, final MagicEvent event) {
                return Collections.singletonList(null);
            }
            @Override
            public Object[] getPlayerChoiceResults(final IUIGameController controller, final MagicGame game, final MagicEvent event) {
                return new Object[1];
            }
            @Override
            public boolean hasOptions(final MagicGame game,final MagicPlayer player,final MagicSource source,final boolean hints) {
                return cost.getEvent(source, player).isSatisfied();
            }
        };
    }

    /** Asks to pay mana, see {@link MagicEvent#payCost}. */
    public static MagicMayChoice Pay(final MagicManaCost cost, final MagicChoice choice) {
        return new MagicMayChoice(
            "Pay " + cost.getText() + "?",
            payMana(cost),
            choice
        );
    }

    public static MagicMayChoice Pay(final MagicManaCost cost) {
        return Pay(cost, MagicChoice.NONE);
    }

    /** Asks to pay life, see {@link MagicEvent#payCost}. */
    public static MagicMayChoice PayLife(final int amount) {
        return new MagicMayChoice(
            "Pay " + amount + " life?",
            new Cost() {
                @Override
                public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
                    return new MagicPayLifeEvent(source, player, amount);
                }
            },
            MagicChoice.NONE
        );
    }

    public static MagicMayChoice Pay(final String cost, final MagicChoice choice) {
        return Pay(MagicManaCost.create(cost), choice);
    }

    public static MagicMayChoice Pay(final String cost) {
        return Pay(cost, MagicChoice.NONE);
    }

    public MagicMayChoice(final String description,final MagicMatchedCostEvent cost) {
        this(description, new Cost() {
            @Override
            public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
                return cost.getEvent(source);
            }
        }, MagicChoice.NONE);
    }

    /** Only asks if the cost can be paid, which is done on resolution. */
    public MagicMayChoice(final String description, final Cost cost, final MagicChoice choice) {
        this(cost, description, choice, satisfied(cost));
    }

    public MagicMayChoice(final String description,final MagicChoice... aChoices) {
        this(null, description, aChoices);
    }

    /**
     * @param description can have PN, SN and RN, which are only filled in as it is shown. The text for these has the id of
     *     a card, which must not be part of the state id.
     */
    private MagicMayChoice(final Cost aCost, final String description, final MagicChoice... aChoices) {
        super(description);
        cost = aCost;

        int validChoices = 0;
        for (final MagicChoice choice : aChoices) {
            if (choice.isValid()) {
                validChoices++;
            }
        }

        choices = new MagicChoice[validChoices];
        int idx = 0;
        for (final MagicChoice choice : aChoices) {
            if (choice.isValid()) {
                choices[idx] = choice;
                idx++;
            }
        }

        MagicTargetChoice localTargetChoice = MagicTargetChoice.NONE;
        int localManaChoiceResultIndex = -1;
        int localTargetChoiceResultIndex = -1;
        for (int index=0;index<choices.length;index++) {
            final MagicChoice choice=choices[index];
            if (choice instanceof MagicTargetChoice choiceOfTarget) {
                localTargetChoice=choiceOfTarget;
                localTargetChoiceResultIndex=index+1;
            } else if (choice instanceof MagicPayManaCostChoice) {
                localManaChoiceResultIndex=index+1;
            }
        }

        targetChoice = localTargetChoice;
        targetChoiceResultIndex = localTargetChoiceResultIndex;
        manaChoiceResultIndex = localManaChoiceResultIndex;
    }

    public MagicMayChoice(final MagicChoice... choices) {
        this(_S1, choices);
    }

    /** Pays the cost that the player was asked for, MagicEvent.NONE if there is none. */
    public MagicEvent getCostEvent(final MagicSource source, final MagicPlayer player) {
        return cost != null ? cost.getEvent(source, player) : MagicEvent.NONE;
    }

    @Override
    public MagicTargetChoice getTargetChoice() {
        return targetChoice;
    }

    @Override
    public int getTargetChoiceResultIndex() {
        return targetChoiceResultIndex;
    }

    @Override
    public int getManaChoiceResultIndex() {
        return manaChoiceResultIndex;
    }

    @Override
    Collection<Object> getArtificialOptions(final MagicGame game, final MagicEvent event) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Object[]> getArtificialChoiceResults(final MagicGame game, final MagicEvent event) {
        final MagicPlayer player = event.getPlayer();
        final MagicSource source = event.getSource();

        final int nrOfChoices = choices.length;
        if (nrOfChoices == 0) {
            return NO_OTHER_CHOICE_RESULTS;
        }

        final int nrOfChoiceResults=nrOfChoices+1;
        final Object[] noChoiceResults=new Object[nrOfChoiceResults];
        noChoiceResults[0]=NO_CHOICE;

        final List<Collection<?>> optionsList=new ArrayList<>(nrOfChoices);
        for (MagicChoice choice : choices) {
            if (!choice.hasOptions(game, player, source, true)) {
                return Collections.singletonList(noChoiceResults);
            }
            optionsList.add(choice.getArtificialOptions(game, event));
        }

        final List<Object[]> choiceResultsList=new ArrayList<>();
        final Object[] yesChoiceResults=new Object[nrOfChoiceResults];
        yesChoiceResults[0]=YES_CHOICE;

        int index=0;
        final LinkedList<Iterator<?>> iterators=new LinkedList<>();
        iterators.addLast(optionsList.get(0).iterator());
        while (index>=0) {
            final Iterator<?> iterator=iterators.getLast();
            if (iterator.hasNext()) {
                index++;
                yesChoiceResults[index]=iterator.next(); // Starts from index 1.
                if (index<nrOfChoices) {
                    iterators.addLast(optionsList.get(index).iterator());
                } else {
                    choiceResultsList.add(Arrays.copyOf(yesChoiceResults,nrOfChoiceResults));
                    index--;
                }
            } else {
                iterators.removeLast();
                index--;
            }
        }

        choiceResultsList.add(noChoiceResults);
        return choiceResultsList;
    }

    @Override
    public Object[] getPlayerChoiceResults(final IUIGameController controller, final MagicGame game, final MagicEvent event) throws UndoClickedException {
        final MagicPlayer player = event.getPlayer();
        final MagicSource source = event.getSource();

        final Object[] choiceResults=new Object[choices.length+1];
        choiceResults[0]=NO_CHOICE;

        final boolean hints = GeneralConfig.getInstance().getSmartTarget();
        for (final MagicChoice choice : choices) {
            if (!choice.hasOptions(game,player,source,hints)) {
                return choiceResults;
            }
        }

        controller.disableActionButton(false);
        final boolean chosen = controller.getMayChoice(source, MagicMessage.replaceName(getDescription(), source, player, event.getRef()));
        if (chosen) {
            // Yes is chosen.
            choiceResults[0]=YES_CHOICE;
            for (int index=0;index<choices.length;index++) {
                final Object[] partialChoiceResults=choices[index].getPlayerChoiceResults(controller,game,event);
                choiceResults[index+1]=partialChoiceResults[0];
            }
        }

        game.snapshot();

        return choiceResults;
    }

}
