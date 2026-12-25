package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.grammar.ScriptTexts.Kind;
import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetHint;
import magic.model.target.MagicTargetType;

/** The text in Groovy scripts has to mean the same to the grammar as it does to the regex. */
public class ScriptTextTest {

    private static ScriptTexts texts;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        texts = ScriptTexts.load();
    }

    /** Text that is put together during a game could not be compared here. */
    @Test
    public void everyTextIsKnown() {
        assertNone("not constant", texts.getUnknown());
    }

    @Test
    public void effectIsSameAsRegex() {
        assertSame(Kind.Effect, 30, MagicRuleEventAction::create, EffectBuilder::buildOrThrow);
    }

    @Test
    public void targetIsSameAsRegex() {
        assertSame(Kind.Target, 50, MagicTargetChoice::new, text -> new MagicTargetChoice(
            MagicTargetHint.None, text, description -> TargetBuilder.buildOrThrow(description, MagicTargetType.values())
        ));
        assertSame(Kind.Filter, 3, MagicTargetFilterFactory::Target, TargetBuilder::buildOrThrow);
    }

    @Test
    public void costIsSameAsRegex() {
        assertSame(Kind.Cost, 4, MagicRegularCostEvent::new, CostBuilder::buildOrThrow);
        assertSame(Kind.Costs, 2, MagicRegularCostEvent::build, text -> new ArrayList<>(CostBuilder.buildAllOrThrow(text)));
    }

    @Test
    public void abilityIsSameAsRegex() {
        assertSame(Kind.Abilities, 5, MagicAbility::getAbilityList, GrantedBuilder::buildOrThrow);
        assertSame(Kind.Activation, 2, MagicPermanentActivation::create, text -> {
            final MagicCardDefinition card = GrammarTesting.viaGrammar(text);
            return card.getActivations().iterator().next();
        });
    }

    /** These have no test, as no script uses them. */
    @Test
    public void otherKindsAreNotUsed() {
        for (final Kind kind : new Kind[] {
            Kind.CostsToCast, Kind.Condition, Kind.Restrictions, Kind.Amount, Kind.Ability, Kind.CardActivation
        }) {
            assertNone(kind.toString(), new ArrayList<>(texts.get(kind)));
        }
    }

    private static void assertSame(
        final Kind kind, final int atLeast, final Function<String, Object> regex, final Function<String, Object> grammar
    ) {
        final Collection<String> all = texts.get(kind);
        final List<String> different = new ArrayList<>();
        for (final String text : all) {
            final Object viaRegex = regex.apply(text);
            assertNotNull(text, viaRegex);
            String diff;
            try {
                diff = ObjectGraph.diff(viaRegex, grammar.apply(text));
            } catch (final RuntimeException ex) {
                diff = ex.toString();
            }
            if (diff != null) {
                different.add(text + "\n    " + diff);
            }
        }
        assertNone("different", different);
        assertTrue("only " + all.size() + " for " + kind, all.size() >= atLeast);
    }
}
