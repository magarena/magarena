package magic.model.event;

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.data.EnglishPlural;
import magic.model.ARG;
import magic.model.MagicAmount;
import magic.model.MagicAmountFactory;
import magic.model.MagicCard;
import magic.model.MagicCounterType;
import magic.model.MagicLocationType;
import magic.model.MagicManaCost;
import magic.model.MagicPermanent;
import magic.model.MagicSource;
import magic.model.RuleMatch;
import magic.model.choice.MagicTargetChoice;
import magic.model.target.MagicOtherCardTargetFilter;
import magic.model.target.MagicOtherPermanentTargetFilter;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

public enum MagicCostEvent {

    SacrificeSelf("Sacrifice (SN|this permanent|this land)") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicSacrificeEvent((MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    SacrificeMultiple("Sacrifice (?<another>another )?(" + ARG.AMOUNT + " )?" + ARG.ANY) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final String chosen = EnglishPlural.describeOne(ARG.any(arg)) + " you control";
            return repeated(arg, arg.permanents(ARG.any(arg) + " you control"), withArticle(chosen), MagicChainEventFactory.Sac);
        }
    },
    BounceSelf("Return SN to its owner's hand") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicBouncePermanentEvent(source, (MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    BounceMultiple("Return ((?<another>another )|" + ARG.AMOUNT + " )?" + ARG.ANY + " to (their|its) owner's hand") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final String chosen = EnglishPlural.describeOne(ARG.any(arg));
            return repeated(arg, arg.permanents(ARG.any(arg)), withArticle(chosen), MagicChainEventFactory.Bounce);
        }
    },
    DiscardAll("Discard( all the cards in)? your hand") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicDiscardHandEvent(source);
        }
    },
    DiscardSelf("Discard SN") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicDiscardSelfEvent((MagicCard)source);
        }
    },
    DiscardCards("Discard " + ARG.AMOUNT + " card(s)?") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amount = ARG.amount(arg);
            return source -> new MagicDiscardEvent(source, amount);
        }
    },
    DiscardCardsRandom("Discard " + ARG.AMOUNT + " card(s)? at random") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amount = ARG.amount(arg);
            return source -> MagicDiscardEvent.Random(source, amount);
        }
    },
    DiscardChosen("Discard " + ARG.ANY) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final String chosen = ARG.any(arg) + " from your hand";
            final Function<MagicSource, MagicTargetChoice> choice = otherCard(arg.cards(chosen), chosen);
            return source -> new MagicDiscardChosenEvent(source, choice.apply(source));
        }
    },
    ExileSelf("Exile SN") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicExileEvent((MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    ExileCardSelf("Exile SN from your graveyard") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicExileSelfEvent((MagicCard)source, MagicLocationType.Graveyard);
        }
    },
    ExileTopNCardsLibrary("Exile the top( " + ARG.AMOUNT + ")? card(s)? of your library") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amount = ARG.amount(arg);
            return source -> new MagicExileTopLibraryEvent(source, amount);
        }
    },
    ExileCards("Exile ((?<another>another )|" + ARG.AMOUNT + " )?(other )?(?<any>.*card.*)") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amt = ARG.amount(arg);
            final String chosen = EnglishPlural.describeOne(ARG.any(arg));
            final Function<MagicSource, MagicTargetChoice> choice = otherCard(arg.cards(ARG.any(arg)), withArticle(chosen));
            return source -> new MagicRepeatedCostEvent(source, choice.apply(source), amt, MagicChainEventFactory.ExileCard);
        }
    },
    ExileMultiple("Exile ((?<another>another )|" + ARG.AMOUNT + " )?" + ARG.ANY) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final String chosen = EnglishPlural.describeOne(ARG.any(arg));
            return repeated(arg, arg.permanents(ARG.any(arg)), withArticle(chosen), MagicChainEventFactory.ExilePerm);
        }
    },
    TapSelf("\\{T\\}") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicTapEvent((MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    ExertSelf("Exert SN") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicExertEvent((MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    UntapSelf("\\{Q\\}") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicUntapEvent((MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    TapMultiple("Tap (?<another>another )?(" + ARG.AMOUNT + " )?untapped " + ARG.ANY) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final String chosen = EnglishPlural.describeOne(ARG.any(arg));
            return repeated(arg, MagicTargetFilterFactory.untapped(arg.permanents(ARG.any(arg))), "an untapped " + chosen, MagicChainEventFactory.Tap);
        }
    },
    UntapMultiple("Untap (?<another>another )?(" + ARG.AMOUNT + " )?tapped " + ARG.ANY) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final String chosen = EnglishPlural.describeOne(ARG.any(arg));
            return repeated(arg, MagicTargetFilterFactory.tapped(arg.permanents(ARG.any(arg))), "a tapped " + chosen, MagicChainEventFactory.Untap);
        }
    },
    PayLife("Pay " + ARG.NUMBER + " life") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int number = ARG.number(arg);
            return source -> new MagicPayLifeEvent(source, number);
        }
    },
    PayHalfLife("Pay half your life, rounded up") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicPayLifeEvent(source, source.getController().getHalfLifeRoundUp());
        }
    },
    PayEnergy("Pay " + ARG.ENERGY) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int energy = ARG.energy(arg);
            return source -> new MagicPayEnergyEvent(source, energy);
        }
    },
    RemoveCounterSelf("Remove " + ARG.AMOUNT + " " + ARG.WORD1 + " counter(s)? from SN") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amount = ARG.amount(arg);
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(arg));
            return source -> new MagicRemoveCounterEvent((MagicPermanent)source, counterType, amount);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    RemoveCounterChosen("Remove a " + ARG.WORD1 + " counter from a creature you control") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(arg));
            return source -> new MagicRemoveCounterChosenEvent(source, counterType);
        }
    },
    AddCounterSelf("Put " + ARG.AMOUNT + " " + ARG.WORD1 + " counter(s)? on SN") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amount = ARG.amount(arg);
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(arg));
            return source -> new MagicAddCounterEvent((MagicPermanent)source, counterType, amount);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    AddCounterChosen("Put a " + ARG.WORD1 + " counter on a creature you control") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(arg));
            return source -> new MagicAddCounterChosenEvent(source, counterType);
        }
    },
    PayMana("(pay )?" + ARG.MANACOST + ARG.EACH) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final MagicManaCost cost = MagicManaCost.create(ARG.manacost(arg));
            final MagicAmount count = ARG.each(arg);
            if (count == MagicAmountFactory.One) {
                return source -> new MagicPayManaCostEvent(source, cost);
            }
            cost.checkCountable();
            return source -> new MagicPayManaCostEvent(source, cost.times(count.getPositiveAmount(source, source.getController())));
        }
    },
    AltManaCost("(pay )?alt mana cost " + ARG.MANACOST) {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final MagicManaCost origCost = MagicManaCost.create(ARG.manacost(arg));
            final MagicManaCost cost = origCost == MagicManaCost.ZERO ? MagicManaCost.NONE : origCost;
            return source -> (source instanceof MagicCard) ?
                MagicPayManaCostEvent.Cast((MagicCard)source, cost) :
                new MagicPayManaCostEvent(source, cost);
        }
    },
    DamageYou("SN deals " + ARG.NUMBER + " damage to you") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final MagicSourceEvent effect = arg.createEffect(arg.group());
            return effect::getEvent;
        }
    },
    DoesntUntap("SN doesn't untap during your next untap step") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final MagicSourceEvent effect = arg.createEffect(arg.group());
            return effect::getEvent;
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    },
    MillSelf("Put the top( " + ARG.AMOUNT + ")? card(s)? of your library into your graveyard") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            final int amount = ARG.amount(arg);
            return source -> new MagicMillEvent(source, amount);
        }
    },
    Processor("Put a card an opponent owns from exile into that player's graveyard") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicProcessorEvent(source);
        }
    },
    PutSelfOnBottomLibrary("Put SN on the bottom of its owner's library") {
        @Override
        public Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg) {
            return source -> new MagicPutOnBottomLibraryEvent((MagicPermanent)source);
        }
        @Override
        public boolean isIndependent() {
            return false;
        }
    }
    ;

    public boolean isIndependent() {
        return true;
    }

    private final Pattern pattern;

    private MagicCostEvent(final String regex) {
        pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }

    public Matcher matched(final String rule) {
        final Matcher matcher = pattern.matcher(rule);
        final boolean matches = matcher.matches();
        if (!matches) {
            throw new RuntimeException("unknown cost: \"" + rule + "\"");
        }
        return matcher;
    }

    private Matcher matcher(final String rule) {
        return pattern.matcher(rule);
    }

    /** Reads the arguments once, for what creates the cost each time it has to be paid. */
    public abstract Function<MagicSource, MagicEvent> getEvent(final RuleMatch arg);

    private static String withArticle(final String chosen) {
        return ("aeiou".indexOf(chosen.charAt(0)) >= 0 ? "an " : "a ") + chosen;
    }

    private static Function<MagicSource, MagicEvent> repeated(
        final RuleMatch arg,
        final MagicTargetFilter<MagicPermanent> filter,
        final String description,
        final MagicChainEventFactory factory
    ) {
        final int amt = ARG.amount(arg);
        if (arg.group("another") != null) {
            return source -> new MagicRepeatedCostEvent(
                source,
                new MagicTargetChoice(new MagicOtherPermanentTargetFilter(filter, (MagicPermanent)source), description),
                amt,
                factory
            );
        }
        final MagicTargetChoice choice = new MagicTargetChoice(filter, description);
        return source -> new MagicRepeatedCostEvent(source, choice, amt, factory);
    }

    /** A card can't be used to pay its own cost. */
    private static Function<MagicSource, MagicTargetChoice> otherCard(final MagicTargetFilter<MagicCard> filter, final String description) {
        final MagicTargetChoice choice = new MagicTargetChoice(filter, description);
        return source -> source instanceof MagicCard ?
            new MagicTargetChoice(new MagicOtherCardTargetFilter(filter, (MagicCard)source), description) :
            choice;
    }

    public static final MagicCostEvent build(final String cost) {
        for (final MagicCostEvent rule : values()) {
            final Matcher arg = rule.matcher(cost);
            // mana cannot be anything else, and how much it is may depend on the game
            if (arg.matches() && (arg.groupCount() == 0 || rule == PayMana || rule.getEvent(RuleMatch.of(arg)).apply(MagicPermanent.NONE).isValid())) {
                return rule;
            }
        }
        throw new RuntimeException("unknown cost \"" + cost + "\"");
    }
}
