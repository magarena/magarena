package magic.model.event;

import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import magic.ai.ArtificialScoringSystem;
import magic.model.MagicCard;
import magic.model.MagicCardList;
import magic.model.MagicColor;
import magic.model.MagicCopyMap;
import magic.model.MagicCopyable;
import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicInteger;
import magic.model.MagicManaCost;
import magic.model.MagicMessage;
import magic.model.MagicObject;
import magic.model.MagicObjectImpl;
import magic.model.MagicPayedCost;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentList;
import magic.model.MagicPlayer;
import magic.model.MagicRandom;
import magic.model.MagicSource;
import magic.model.MagicSubType;
import magic.model.MagicTuple;
import magic.model.MurmurHash3;
import magic.model.action.LoseGameAction;
import magic.model.action.MagicCardAction;
import magic.model.action.MagicCardOnStackAction;
import magic.model.action.MagicItemOnStackAction;
import magic.model.action.MagicPermanentAction;
import magic.model.action.MagicPlayerAction;
import magic.model.action.MagicTargetAction;
import magic.model.choice.MagicCardChoiceResult;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.choice.MagicDeclareAttackersResult;
import magic.model.choice.MagicDeclareBlockersResult;
import magic.model.choice.MagicExcludeResult;
import magic.model.choice.MagicPayManaCostResult;
import magic.model.choice.MagicPlayChoiceResult;
import magic.model.choice.MagicTargetChoice;
import magic.model.condition.MagicCondition;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicDefaultTargetPicker;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetNone;
import magic.model.target.MagicTargetPicker;

public class MagicEvent implements MagicCopyable {

    public static final Object[] NO_CHOICE_RESULTS = new Object[0];
    public static final MagicCopyable NO_REF = new MagicInteger(-1);

    public static final MagicEvent NONE = new MagicEvent(MagicSource.NONE, MagicPlayer.NONE, NO_REF, MagicEventAction.NONE, "");

    private final MagicSource source;
    private final MagicPlayer player;
    private final MagicChoice choice;
    private final MagicTargetPicker<?> targetPicker;
    private final MagicEventAction action;
    private final Predicate<MagicEvent> condition;

    private String generatedDescription;
    private final String sourceDescription;
    private final MagicCopyable ref;
    private final boolean isCost;

    private Object[] chosen;
    private MagicTarget chosenTarget;

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,choice,targetPicker,ref,action,description,event -> true);
    }

    /**
     * The condition is what has to be true for it to be satisfied, besides that there is something to choose. It is shared with
     * copies in other games, so it only uses the source and player of the event that it is given.
     */
    protected MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description,
        final Predicate<MagicEvent> condition
    ) {
        this(source,player,choice,targetPicker,ref,action,description,condition,false);
    }

    private MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description,
        final Predicate<MagicEvent> condition,
        final boolean isCost
    ) {
        assert source != null : "source is null";
        assert player != null : "player is null";
        assert choice != null : "choice is null";
        assert targetPicker != null : "targetPicker is null";
        assert ref          != null : "ref is null";
        assert action       != null : "action is null";
        assert description  != null : "description is null";
        assert condition    != null : "condition is null";
        this.source=source;
        this.player=player;
        this.choice=choice;
        this.targetPicker=targetPicker;
        this.ref=ref;
        this.action=action;
        this.sourceDescription=description;
        this.condition=condition;
        this.isCost=isCost;
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final int ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,choice,targetPicker,new MagicInteger(ref),action,description);
    }


    public MagicEvent(
        final MagicSource source,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),choice,targetPicker,ref,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final int ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),choice,targetPicker,new MagicInteger(ref),action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,choice,targetPicker,NO_REF,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicChoice choice,
        final MagicTargetPicker<?> targetPicker,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),choice,targetPicker,NO_REF,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,choice,MagicDefaultTargetPicker.create(),ref,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final int ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,choice,MagicDefaultTargetPicker.create(),new MagicInteger(ref),action,description);
    }


    public MagicEvent(
        final MagicSource source,
        final MagicChoice choice,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),choice,MagicDefaultTargetPicker.create(),ref,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicChoice choice,
        final int ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),choice,MagicDefaultTargetPicker.create(),new MagicInteger(ref),action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicChoice choice,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,choice,MagicDefaultTargetPicker.create(),NO_REF,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicChoice choice,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),choice,MagicDefaultTargetPicker.create(),NO_REF,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,MagicChoice.NONE,MagicDefaultTargetPicker.create(),ref,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final int ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,MagicChoice.NONE,MagicDefaultTargetPicker.create(),new MagicInteger(ref),action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicCopyable ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),MagicChoice.NONE,MagicDefaultTargetPicker.create(),ref,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final int ref,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),MagicChoice.NONE,MagicDefaultTargetPicker.create(),new MagicInteger(ref),action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicPlayer player,
        final MagicEventAction action,
        final String description
    ) {
        this(source,player,MagicChoice.NONE,MagicDefaultTargetPicker.create(),NO_REF,action,description);
    }

    public MagicEvent(
        final MagicSource source,
        final MagicEventAction action,
        final String description
    ) {
        this(source,source.getController(),MagicChoice.NONE,MagicDefaultTargetPicker.create(),NO_REF,action,description);
    }

    protected static final Predicate<MagicEvent> sourceHas(final MagicCondition condition) {
        return event -> condition.accept(event.getSource());
    }

    private MagicEvent(final MagicCopyMap copyMap, final MagicEvent sourceEvent) {
        copyMap.put(sourceEvent,this);

        source = copyMap.copy(sourceEvent.source);
        player = copyMap.copy(sourceEvent.player);
        choice = sourceEvent.choice;
        targetPicker = sourceEvent.targetPicker;
        ref = copyMap.copy(sourceEvent.ref);
        action = sourceEvent.action;
        condition = sourceEvent.condition;
        sourceDescription = sourceEvent.sourceDescription;
        generatedDescription = sourceEvent.generatedDescription;
        isCost = sourceEvent.isCost;
    }

    /**
     * The copy is a plain event, whatever the class of this one is. That is the same event, as all that an event is and does
     * is in the fields above: no method can be overridden and CopyTest checks that no subclass has fields.
     */
    @Override
    public final MagicEvent copy(final MagicCopyMap copyMap) {
        return this == NONE ? this : new MagicEvent(copyMap, this);
    }

    public final boolean isValid() {
        return this != NONE;
    }

    public final MagicSource getSource() {
        return source;
    }

    public final MagicPlayer getPlayer() {
        return player;
    }

    public final boolean hasRef() {
        return ref != NO_REF;
    }

    public final MagicPermanent getPermanent() {
        return (MagicPermanent)source;
    }

    public final MagicCopyable getRef() {
        return ref;
    }

    public final MagicObject getRefObject() {
        return (MagicObject)ref;
    }

    public final MagicPermanent getRefPermanent() {
        if (ref instanceof MagicItemOnStack item) {
            // occurs when event is MagicStackGetChoicesEvent
            return item.getEvent().getRefPermanent();
        }
        return (MagicPermanent)ref;
    }

    public final MagicPermanentList getRefPermanentList() {
        return (MagicPermanentList)ref;
    }

    public final MagicCardList getRefCardList() {
        return (MagicCardList)ref;
    }

    public final MagicPlayer getRefPlayer() {
        return (MagicPlayer)ref;
    }

    public final MagicItemOnStack getRefItemOnStack() {
        return (MagicItemOnStack)ref;
    }

    public final MagicCardOnStack getRefCardOnStack() {
        return (MagicCardOnStack)ref;
    }

    public final MagicCard getRefCard() {
        return (MagicCard)ref;
    }

    public final MagicSource getRefSource() {
        return (MagicSource)ref;
    }

    public final MagicTarget getRefTarget() {
        return (MagicTarget)ref;
    }

    public final MagicCounterType getRefCounterType() {
        return (MagicCounterType)ref;
    }

    public final MagicManaCost getRefManaCost() {
        return (MagicManaCost)ref;
    }

    public final MagicTuple getRefTuple() {
        return (MagicTuple)ref;
    }

    public final int getRefInt() {
        return ((MagicInteger)ref).value;
    }

    public final MagicPayedCost getRefPayedCost() {
        return (MagicPayedCost)ref;
    }

    public final MagicSourceEvent getRefSourceEvent() {
        return (MagicSourceEvent)ref;
    }

    public final MagicCard getCard() {
        return (MagicCard)source;
    }

    public final MagicCard getSourceCard() {
        return source instanceof MagicPermanent permanent ? permanent.getCard() : getCard();
    }

    public final MagicCardOnStack getCardOnStack() {
        return (MagicCardOnStack)source;
    }

    public final MagicItemOnStack getItemOnStack() {
        return (MagicItemOnStack)source;
    }

    public final int getX() {
        if (ref instanceof MagicPayedCost cost) {
            return cost.getX();
        } else {
            // occurs when event is MagicStackGetChoicesEvent
            return getRefItemOnStack().getEvent().getX();
        }
    }

    public final boolean hasChoice() {
        return choice.isValid();
    }

    public final MagicChoice getChoice() {
        return choice;
    }

    public final MagicTargetPicker<?> getTargetPicker() {
        return targetPicker;
    }

    public final List<Object[]> getArtificialChoiceResults(final MagicGame game) {
        final long start = System.currentTimeMillis();
        final List<Object[]> choices = choice.getArtificialChoiceResults(game,this);
        final long time = System.currentTimeMillis() - start;
        if (time > 1000) {
            System.err.println("WARNING. ACR:  " + choice.getDescription() + getDescription() + " time: " + time);
            /*
            if (getClass().desiredAssertionStatus()) {
                throw new GameException("ACR:  " + choice.getDescription() + description + " time: " + time, game);
            }
            */
        }
        return choices;
    }

    public final Object[] getSimulationChoiceResult(final MagicGame game, final MagicRandom rng) {
        final long start = System.currentTimeMillis();
        final Object[] res = choice.getSimulationChoiceResult(game,this,rng);
        final long time = System.currentTimeMillis() - start;
        if (time > 1000) {
            System.err.println("WARNING. RCR:  " + choice.getDescription() + getDescription() + " time: " + time);
            /*
            if (getClass().desiredAssertionStatus()) {
                throw new GameException("RCR:  " + choice.getDescription() + description + " time: " + time, game);
            }
            */
        }
        return res;
    }

    public final MagicTargetChoice getTargetChoice() {
        if (this == NONE) {
            throw new RuntimeException("getTargetChoice called on MagicEvent.NONE");
        }
        return chosen != null ? choice.getTargetChoice(chosen) : choice.getTargetChoice();
    }

    public final void clearTargetChoice(Object[] choiceResults) {
        choiceResults[getTargetChoiceResultIndex()] = null;
    }

    public final void setTargetChoice(Object[] choiceResults) {
        choiceResults[getTargetChoiceResultIndex()] = getTarget();
    }

    public final int getTargetChoiceResultIndex() {
        return choice.getTargetChoiceResultIndex();
    }

    public final int getManaChoiceResultIndex() {
        return choice.getManaChoiceResultIndex();
    }

    public final String getDescription(final Object[] choiceResults) {
        return MagicMessage.replaceChoices(getDescription(), choiceResults);
    }

    public final String getChoiceDescription() {
        final String tDescription=getDescription(MagicEvent.NO_CHOICE_RESULTS);
        if (tDescription.length() > 0) {
            return tDescription;
        }
        return hasChoice()?choice.getDescription():"";
    }

    public final MagicTarget getTarget() {
        for (final Object obj : chosen) {
            if (obj instanceof MagicTarget target) {
                return target;
            }
        }
        throw new RuntimeException("Unable to find target");
    }

    public final boolean isMode(final int mode) {
        return (Integer)chosen[0] == mode;
    }

    public final boolean isYes() {
        return MagicChoice.isYesChoice(chosen[0]);
    }

    public final boolean isNo() {
        return MagicChoice.isNoChoice(chosen[0]);
    }

    /** Pays the cost that was asked for, false if the player said no or can not pay it any more. */
    public final boolean payCost(final MagicGame game) {
        final MagicEvent cost = getAcceptedCost();
        if (cost == NONE || !cost.isSatisfied()) {
            return false;
        }
        game.addEvent(cost);
        return true;
    }

    /** Pays the cost that was asked for and then does the action, which knows the mana that was paid. */
    public final void payCost(final MagicGame game, final MagicCopyable aRef, final MagicEventAction then) {
        final MagicEvent cost = getAcceptedCost();
        if (cost != NONE && cost.isSatisfied()) {
            game.addEvent(new MagicEvent(source, player, cost.getChoice(), aRef, then, cost.sourceDescription));
        }
    }

    public final void payCost(final MagicGame game, final MagicEventAction then) {
        payCost(game, ref, then);
    }

    private MagicEvent getAcceptedCost() {
        return isYes() ? ((MagicMayChoice)choice).getCostEvent(source, player) : NONE;
    }

    public final boolean isBuyback() {
        return getCardOnStack().isKicked();
    }

    public final boolean isKicked() {
        return getCardOnStack().isKicked();
    }

    public final int getKickerFromChosen() {
        return (Integer)chosen[1];
    }

    public final MagicDeclareBlockersResult getBlockers() {
        return (MagicDeclareBlockersResult)chosen[0];
    }

    public final MagicDeclareAttackersResult getAttackers() {
        return (MagicDeclareAttackersResult)chosen[0];
    }

    public final MagicExcludeResult getExclude() {
        return (MagicExcludeResult)chosen[0];
    }

    public final MagicPlayChoiceResult getPlayChoice() {
        return (MagicPlayChoiceResult)chosen[0];
    }

    public final MagicCardChoiceResult getCardChoice() {
        return (MagicCardChoiceResult)chosen[0];
    }

    public final MagicColor getChosenColor() {
        for (Object obj : chosen) {
            if (obj instanceof MagicColor color) {
                return color;
            }
        }
        throw new RuntimeException("Unable to find chosen color");
    }

    public final MagicSubType getChosenSubType() {
        for (Object obj : chosen) {
            if (obj instanceof MagicSubType subType) {
                return subType;
            }
        }
        throw new RuntimeException("Unable to find chosen subType");
    }

    public final MagicPayManaCostResult getPaidMana() {
        for (Object obj : chosen) {
            if (obj instanceof MagicPayManaCostResult payment) {
                return payment;
            }
        }
        throw new RuntimeException("Unable to find paid mana");
    }

    public final Object[] getChosen() {
        return chosen;
    }

    private MagicTarget getLegalTarget(final MagicGame game) {
        for (final Object obj : chosen) {
            if (obj instanceof MagicTarget target) {
                return getLegalTarget(game, target);
            }
        }
        return null;
    }

    private final MagicTarget getLegalTarget(final MagicGame game, final MagicTarget target) {
        final MagicTargetChoice targetChoice = getTargetChoice();
        if (game.isLegalTarget(player,source,targetChoice,target)) {
            return target;
        } else {
            return MagicTargetNone.getInstance();
        }
    }

    public final boolean hasLegalTarget() {
        return chosenTarget != MagicTargetNone.getInstance();
    }

    public final boolean isValid(final MagicGame game, final Object[] choiceResults) {
        chosen = choiceResults;
        chosenTarget = getLegalTarget(game);
        final boolean countered =
            getTargetChoice().isValid() &&
            getTargetChoice().isTargeted() &&
            chosenTarget == MagicTargetNone.getInstance();
        chosen = null;
        chosenTarget = null;
        return !countered;
    }

    public final boolean processTarget(final MagicGame game, final MagicTargetAction effect) {
        final MagicTarget target = chosenTarget;
        if (target != MagicTargetNone.getInstance()) {
            effect.doAction(target);
            return true;
        } else {
            return false;
        }
    }

    public final List<MagicTarget> listTarget() {
        final MagicTarget target = chosenTarget;
        return target != MagicTargetNone.getInstance() ? Collections.singletonList(target) : Collections.emptyList();
    }

    public final boolean processPermanent(final MagicGame game, final MagicPermanentAction effect) {
        final MagicPermanent target = getPermanent();
        if (target.isValid()) {
            effect.doAction(target);
            return true;
        } else {
            return false;
        }
    }

    public final boolean processRefPermanent(final MagicGame game, final MagicPermanentAction effect) {
        final MagicPermanent target = getRefPermanent();
        if (target.isValid()) {
            effect.doAction(target);
            return true;
        } else {
            return false;
        }
    }

    public final boolean processTargetPermanent(final MagicGame game, final MagicPermanentAction effect) {
        final MagicTarget target = chosenTarget;
        if (target instanceof MagicPermanent permanent) {
            effect.doAction(permanent);
            return true;
        } else {
            return false;
        }
    }

    public final List<MagicPermanent> listTargetPermanent() {
        final MagicTarget target = chosenTarget;
        return target instanceof MagicPermanent permanent ? Collections.singletonList(permanent) : Collections.emptyList();
    }

    public final List<MagicPlayer> listTargetController() {
        final MagicTarget target = chosenTarget;
        return target != MagicTargetNone.getInstance() ? Collections.singletonList(target.getController()) : Collections.emptyList();
    }

    public final boolean processTargetCardOnStack(final MagicGame game, final MagicCardOnStackAction effect) {
        final MagicTarget target = chosenTarget;
        if (target.isSpell()) {
            effect.doAction((MagicCardOnStack)target);
            return true;
        } else {
            return false;
        }
    }

    public final boolean processTargetItemOnStack(final MagicGame game, final MagicItemOnStackAction effect) {
        final MagicTarget target = chosenTarget;
        if (target instanceof MagicItemOnStack item) {
            effect.doAction(item);
            return true;
        } else {
            return false;
        }
    }

    public final List<MagicItemOnStack> listTargetItem() {
        final MagicTarget target = chosenTarget;
        return target instanceof MagicItemOnStack item ? Collections.singletonList(item) : Collections.emptyList();
    }

    public final void processChosenCards(final MagicGame game, final MagicCardAction effect) {
        for (final MagicCard card : getCardChoice()) {
            effect.doAction(card);
        }
    }

    public final boolean processTargetCard(final MagicGame game, final MagicCardAction effect) {
        final MagicTarget target = chosenTarget;
        if (target.isSpell()) {
            effect.doAction((MagicCard)target);
            return true;
        } else {
            return false;
        }
    }

    public final List<MagicCard> listTargetCard() {
        final MagicTarget target = chosenTarget;
        return target.isSpell() ? Collections.singletonList((MagicCard)target) : Collections.emptyList();
    }

    public final boolean processTargetPlayer(final MagicGame game, final MagicPlayerAction effect) {
        final MagicTarget target = chosenTarget;
        if (target instanceof MagicPlayer targetPlayer) {
            effect.doAction(targetPlayer);
            return true;
        } else {
            return false;
        }
    }

    public final List<MagicPlayer> listTargetPlayer() {
        final MagicTarget target = chosenTarget;
        return target instanceof MagicPlayer targetPlayer ? Collections.singletonList(targetPlayer) : Collections.emptyList();
    }

    private static final void payManaCost(final MagicGame game, final MagicPlayer player, final MagicPayManaCostResult result) {
        result.doAction(game,player);
        // Let each payed mana cost influence score.
        game.changeScore(ArtificialScoringSystem.getManaScore(result.getConverted()));
    }

    public final void payManaCost(final MagicGame game) {
        final int manaIndex=getManaChoiceResultIndex();
        assert manaIndex < chosen.length :
            this + "\n" +
            "manaIndex " + manaIndex + " from " + choice + " is outside of chosen with size " + chosen.length;
        // Result can be null when paying cost is optional.
        if (manaIndex >= 0 && chosen[manaIndex] != null) {
            assert chosen[manaIndex] instanceof MagicPayManaCostResult :
                this + "\n" +
                "manaIndex " + manaIndex + " from " + choice + " is " + chosen[manaIndex].getClass() + " instead of MagicPayManaCostResult";
            payManaCost(game,player,(MagicPayManaCostResult)chosen[manaIndex]);
        }
    }

    public final void executeEvent(final MagicGame game,final Object[] choiceResults) {
        chosen = choiceResults;
        chosenTarget = getLegalTarget(game);
        if (isCost() && chosenTarget == MagicTargetNone.getInstance()) {
            game.doAction(new LoseGameAction(player, LoseGameAction.ILLEGAL_REASON));
        } else {
            payManaCost(game);
            action.executeEvent(game,this);
        }
        chosen = null;
        chosenTarget = null;
    }

    public final void executeAllEvents(final MagicGame game, final MagicSourceEvent... sourceEvents) {
        for (MagicSourceEvent sourceEvent : sourceEvents) {
            sourceEvent.getAction().executeEvent(game, this);
        }
    }

    public final void executeModalEvent(final MagicGame game, final MagicSourceEvent... sourceEvents) {
        for (int i = 0; i < sourceEvents.length; i++) {
            if (isMode(i+1)) {
                sourceEvents[i].getAction().executeEvent(game, this);
                break;
            }
        }
    }

    public final boolean isSatisfied() {
        return condition.test(this) && choice.hasOptions(player.getGame(), player, source, false);
    }

    @Override
    public final String toString() {
        return "EVENT: " + source + " " + getDescription() + " " + (hasChoice() ? choice.getDescription() : "");
    }

    public final long getStateId() {
        return MurmurHash3.hash(new long[] {
            //don't call getStateId if source is MagicItemOnStack to avoid infinite loop
            (source instanceof MagicItemOnStack) ? -1L : source.getStateId(),
            player.getId(),
            choice.hashCode(),
            targetPicker.hashCode(),
            action.hashCode(),
            // Generated description depends on source, player and ref (all those are input to the hash)
            // and sourceDescription. We can just use sourceDescription directly
            MagicMessage.getHashCode(sourceDescription),
            MagicObjectImpl.getStateId(ref),
            isCost ? 1L : -1L,
        });
    }

    public final MagicEventAction getEventAction() {
        return action;
    }

    public final String getDescription() {
        if (generatedDescription == null) {
            generatedDescription = MagicMessage.replaceName(sourceDescription, source, player, ref);
        }
        return generatedDescription;
    }

    /** The same event as a cost, which has to be paid. If that is no longer possible then the play was not legal. */
    public final MagicEvent asCost() {
        return this == NONE || isCost ? this :
            new MagicEvent(source, player, choice, targetPicker, ref, action, sourceDescription, condition, true);
    }

    public final boolean isCost() {
        return isCost;
    }
}
