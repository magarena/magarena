package magic.model.event;

import java.util.List;

import magic.grammar.RulesParser;
import magic.grammar.RulesText;
import magic.model.ARG;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicPayedCost;
import magic.model.MagicSource;
import magic.model.action.PutItemOnStackAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.stack.MagicAbilityOnStack;

public abstract class MagicCardAbilityActivation extends MagicHandCastActivation {

    // made once, as a function has another hash code each time that it is made
    private final MagicEventAction PUT_ON_STACK = this::putOnStack;

    final String name;

    public MagicCardAbilityActivation(final MagicCondition[] conditions, final MagicActivationHints hints, final String aName) {
        super(
            conditions,
            hints,
            aName
        );
        name = aName;
    }

    public MagicCardAbilityActivation(final MagicActivationHints hints, final String aName) {
        this(MagicActivation.NO_COND, hints, aName);
    }

    public abstract MagicEvent getCardEvent(final MagicCard card, final MagicPayedCost payedCost);

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return new MagicEvent(
            source,
            PUT_ON_STACK,
            "Play activated ability of SN."
        );
    }

    private void putOnStack(final MagicGame game, final MagicEvent event) {
        final MagicAbilityOnStack abilityOnStack = new MagicAbilityOnStack(
            this,
            getCardEvent(event.getCard(), game.getPayedCost())
        );
        game.doAction(new PutItemOnStackAction(abilityOnStack));
    }

    @Override
    final boolean hasAdditionalCost() {
        return false;
    }

    @Override
    final MagicChoice getChoice(final MagicCard source) {
        return getCardEvent(source, MagicPayedCost.NO_COST).getChoice();
    }

    public static final MagicCardAbilityActivation create(final String act, final MagicLocationType loc) {
        return create(RulesText.parser(), act, loc);
    }

    public static final MagicCardAbilityActivation create(final RulesParser parser, final String act, final MagicLocationType loc) {
        final String[] token = act.split(ARG.COLON, 2);

        // build the actual costs
        final String costs = token[0];
        final List<MagicMatchedCostEvent> matchedCostEvents = parser.costs(costs);
        assert matchedCostEvents.size() > 0;

        // add restriction as a MagicMatchedCostEvent
        final String[] part = token[1].split(ActivationRestriction);
        for (int i = 1; i < part.length; i++) {
            matchedCostEvents.addAll(parser.restrictions(part[i]));
        }

        // parse the effect
        final String rule = part[0];
        return create(matchedCostEvents, parser.effect(rule), loc);
    }

    /** The costs include any restrictions. */
    public static MagicCardAbilityActivation create(
        final List<MagicMatchedCostEvent> matchedCostEvents,
        final MagicSourceEvent sourceEvent,
        final MagicLocationType loc
    ) {
        boolean isIndependent = sourceEvent.isIndependent();
        for (final MagicMatchedCostEvent matched : matchedCostEvents) {
            isIndependent &= matched.isIndependent();
        }

        return new MagicCardAbilityActivation(
            sourceEvent.getConditions(),
            new MagicActivationHints(
                sourceEvent.getTiming(),
                isIndependent
            ),
            sourceEvent.getName()
        ) {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                return MagicMatchedCostEvent.getCostEvent(matchedCostEvents, source);
            }

            @Override
            public MagicEvent getCardEvent(final MagicCard source, final MagicPayedCost payedCost) {
                return sourceEvent.getEvent(source, payedCost);
            }

            @Override
            public void change(final MagicCardDefinition cdef) {
                switch (loc) {
                    case OwnersHand:
                        cdef.addHandAct(this);
                        break;
                    case Graveyard:
                        cdef.addGraveyardAct(this);
                        break;
                    default:
                        throw new RuntimeException("unknown location: \"" + loc + "\"");
                }
            }
        };
    }
}
