package magic.grammar;

import java.util.List;

import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;
import magic.model.MagicAmount;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;

/**
 * Builds what a rules text stands for. Every method throws a RuntimeException if the text is not supported.
 * <p>
 * {@link RulesText#parser} is the one that the game uses.
 */
public interface RulesParser {

    /** To be called before several threads use the parser. */
    default void initialize() {}

    /** adds the ability that the text describes */
    void addAbility(final String text, final MagicAbilityStore store);

    /** adds a single ability that is given to something, which can also be a limitation such as "can't block" */
    void addGranted(final String text, final MagicAbilityStore store);

    /** all abilities of a list that is given to something, such as "flying and lifelink" */
    MagicAbilityList abilities(final String text);

    MagicSourceEvent effect(final String text);

    /** the effect of a spell, throws ScriptParseException if the text would mean something else on this card than what it says */
    default MagicSourceEvent spellEffect(final String text, final MagicCardDefinition card) {
        return effect(text);
    }

    /** one if the text is null or empty */
    MagicAmount amount(final String text);

    MagicRegularCostEvent cost(final String text);

    List<MagicMatchedCostEvent> costs(final String text);

    /** the costs to cast a spell for, in which the mana takes the place of its mana cost */
    List<MagicMatchedCostEvent> costsToCast(final String text);

    /** a single condition */
    MagicCondition condition(final String text);

    /** all conditions of when something can be done, such as "only during combat and only once each turn" */
    List<MagicMatchedCostEvent> restrictions(final String text);

    MagicTargetFilter<MagicPermanent> permanents(final String description);

    MagicTargetFilter<MagicCard> cards(final String description);

    MagicTargetFilter<MagicPlayer> players(final String description);

    /** spells and abilities */
    MagicTargetFilter<MagicItemOnStack> itemsOnStack(final String description);

    /** any kind of target */
    MagicTargetFilter<MagicTarget> targets(final String description);
}
