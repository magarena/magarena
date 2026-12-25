package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.RuleMatch;

/**
 * Decides which abilities a parsed trigger stands for.
 * <p>
 * The grammar describes sentences without regard for what the game supports, the
 * tables here say which combinations of subject and verb have an ability.
 */
final class TriggerBuilder {

    private TriggerBuilder() {}

    enum Subject {
        Self,
        SelfOrAnother,
        Other
    }

    /** What a permanent does, with the ability for each kind of subject or null if there is none. */
    enum Verb {
        Enters(MagicAbility.EntersEffect, MagicAbility.SelfOrAnotherEntersEffect, MagicAbility.OtherEntersEffect),
        EntersUnderYourControl(MagicAbility.OtherYouControlEntersEffect, MagicAbility.SelfOrAnotherYouControlEntersEffect),
        EntersUnderOpponentsControl(MagicAbility.OtherOppControlEntersEffect, null),
        Leaves(MagicAbility.LeavesEffect, MagicAbility.SelfOrAnotherLeavesEffect),
        Dies(MagicAbility.OtherDiesEffect, MagicAbility.SelfOrAnotherDiesEffect),
        // only for certain effects, see special
        PutIntoGraveyardFromAnywhere(null, null, null),

        Attacks(MagicAbility.AnyAttacksEffect),
        AttacksAlone(MagicAbility.AnyAttacksAloneEffect),
        AttacksYou(MagicAbility.AnyAttacksYouEffect),
        AttacksAndIsNotBlocked(MagicAbility.AnyAttacksNotBlockedEffect),
        Blocks(MagicAbility.CreatureBlocksEffect),
        BlocksPermanent(MagicAbility.BlocksCreatureEffect, null, null),
        BecomesBlocked(MagicAbility.BecomesBlockedEffect),
        BecomesBlockedBy(MagicAbility.BecomesBlockedByEffect, null, null),
        BecomesBlockedByOneOrMore(null, null, null),

        DealsDamage(MagicAbility.DamageToAny),
        DealsDamageToYou(MagicAbility.DamageToYou),
        DealsDamageToTarget(MagicAbility.DamageToTarget),
        IsDealtDamage(MagicAbility.DealtDamage),

        BecomesTapped(MagicAbility.AnyTappedEffect),
        BecomesUntapped(MagicAbility.UntappedEffect),
        BecomesTarget(MagicAbility.WhenSNTargeted, null, MagicAbility.WhenTargeted),
        BecomesMonstrous(MagicAbility.WhenMonstrous, null, null),
        BecomesRenowned(MagicAbility.WhenRenowned, null, null),
        IsTurnedFaceUp(MagicAbility.WhenOtherFaceUpEffect),
        Explores(MagicAbility.ExploreTrigger),
        Exploits(MagicAbility.WhenExploit, null, null);

        private final MagicAbility self;
        private final MagicAbility selfOrAnother;
        private final MagicAbility other;

        /** same ability for any single permanent */
        Verb(final MagicAbility any) {
            this(any, null);
        }

        Verb(final MagicAbility any, final MagicAbility aSelfOrAnother) {
            this(any, aSelfOrAnother, any);
        }

        Verb(final MagicAbility aSelf, final MagicAbility aSelfOrAnother, final MagicAbility aOther) {
            self = aSelf;
            selfOrAnother = aSelfOrAnother;
            other = aOther;
        }

        private MagicAbility getAbility(final Subject subject) {
            switch (subject) {
                case Self:
                    return self;
                case SelfOrAnother:
                    return selfOrAnother;
                default:
                    return other;
            }
        }
    }

    enum Player {
        You,
        Opponent,
        Any
    }

    /** What a player does, with the ability for each player or null if there is none. */
    enum Action {
        CastsSelf(MagicAbility.YouCastSN, null, null),
        CastsSpellThatTargetsSelf(MagicAbility.HeroicEffect, null, null),
        CastsSpell(MagicAbility.YouCastSpellEffect, MagicAbility.OpponentCastSpellEffect, MagicAbility.PlayerCastSpellEffect),
        Sacrifices(MagicAbility.YouSacrificeEffect, null, MagicAbility.PlayerSacrificeEffect),
        GainsLife(MagicAbility.WhenGainLife, null, null),
        Draws(MagicAbility.WhenDrawCard, MagicAbility.WhenOppDrawCard, MagicAbility.WhenPlayerDrawCard),
        CyclesSelf(MagicAbility.CycleEffect, null, null),
        Cycles(null, null, MagicAbility.CycleOtherEffect),
        Discards(null, MagicAbility.WheneverOpponentDiscard, MagicAbility.WheneverPlayerDiscard),
        CyclesOrDiscards(MagicAbility.WheneverYouCycleOrDiscard, null, null),
        Scries(MagicAbility.WhenYouScry, null, null),
        Surveils(MagicAbility.WhenYouSurveil, null, null),
        Exerts(MagicAbility.WhenTrigger, null, null),
        PutsCounters(MagicAbility.WhenYouPutOneOrMoreCountersOnPermanent, null, null),
        BecomesTarget(MagicAbility.WhenYouTargeted, null, null);

        private final MagicAbility you;
        private final MagicAbility opponent;
        private final MagicAbility any;

        Action(final MagicAbility aYou, final MagicAbility aOpponent, final MagicAbility aAny) {
            you = aYou;
            opponent = aOpponent;
            any = aAny;
        }

        private MagicAbility getAbility(final Player player) {
            switch (player) {
                case You:
                    return you;
                case Opponent:
                    return opponent;
                default:
                    return any;
            }
        }
    }

    /** A step of a turn, with the ability for the turns of each player or null if there is none. */
    enum Step {
        Upkeep(MagicAbility.YourUpkeepEffect, MagicAbility.OppUpkeepEffect, MagicAbility.EachUpkeepEffect),
        DrawStep(MagicAbility.YourDrawStepEffect, MagicAbility.OppDrawStepEffect, MagicAbility.EachDrawStepEffect),
        EndStep(MagicAbility.YourEndStepEffect, null, MagicAbility.EndStepEffect);

        private final MagicAbility you;
        private final MagicAbility opponent;
        private final MagicAbility any;

        Step(final MagicAbility aYou, final MagicAbility aOpponent, final MagicAbility aAny) {
            you = aYou;
            opponent = aOpponent;
            any = aAny;
        }

        private MagicAbility getAbility(final Player player) {
            switch (player) {
                case You:
                    return you;
                case Opponent:
                    return opponent;
                default:
                    return any;
            }
        }
    }

    /** Two verbs for which there is a single ability. */
    private enum Pair {
        EntersOrDies(Verb.Enters, Verb.Dies, MagicAbility.EntersDiesEffect, true),
        EntersOrAttacks(Verb.Enters, Verb.Attacks, MagicAbility.EntersAttackEffect, true),
        AttacksOrBlocks(Verb.Attacks, Verb.Blocks, MagicAbility.CreatureAttacksOrBlocksEffect, false),
        BlocksOrBecomesBlocked(Verb.Blocks, Verb.BecomesBlocked, MagicAbility.BlocksOrBlockedEffect, false),
        BlocksOrBecomesBlockedBy(Verb.Blocks, Verb.BecomesBlockedBy, MagicAbility.BlocksOrBlockedByEffect, true),
        BlocksOrBecomesBlockedByOneOrMore(
            Verb.Blocks, Verb.BecomesBlockedByOneOrMore, MagicAbility.BlocksOrBecomesBlockedByOneOrMoreEffect, true
        );

        private final Verb first;
        private final Verb second;
        private final MagicAbility ability;
        private final boolean selfOnly;

        Pair(final Verb aFirst, final Verb aSecond, final MagicAbility aAbility, final boolean aSelfOnly) {
            first = aFirst;
            second = aSecond;
            ability = aAbility;
            selfOnly = aSelfOnly;
        }

        private boolean matches(final Subject subject, final Verb aFirst, final Verb aSecond) {
            return first == aFirst && second == aSecond &&
                (subject == Subject.Self || subject == Subject.Other && !selfOnly);
        }
    }

    // same text as in MagicAbility.LeavesReturnExile
    private static final Pattern RETURN_EXILED = Pattern.compile(
        "(each player returns|return) (the exiled card(s)? |all cards exiled with it |all cards exiled with SN )?to the battlefield (under (its|their) owner('s|s') control|all cards he or she owns exiled with SN).(\\.)?",
        Pattern.CASE_INSENSITIVE
    );
    // same text as in MagicAbility.Kinship
    private static final Pattern KINSHIP = Pattern.compile(
        "you may look at the top card of your library\\. If it shares a creature type with SN, you may reveal it\\. If you do, (?<effect>.+)",
        Pattern.CASE_INSENSITIVE
    );
    private static final String SHUFFLE_GRAVEYARD = "its owner shuffles his or her graveyard into his or her library.";
    private static final String SHUFFLE_SELF = "shuffle it into its owner's library.";

    /** An ability together with its arguments. */
    static final class Part implements RuleMatch {
        private final MagicAbility ability;
        private final String text;
        private final Map<String, String> arguments;

        private Part(final MagicAbility aAbility, final String aText, final Map<String, String> aArguments) {
            ability = aAbility;
            text = aText;
            arguments = aArguments;
        }

        MagicAbility getAbility() {
            return ability;
        }

        void addAbility(final MagicAbilityStore store) {
            ability.addAbility(store, this);
        }

        @Override
        public String group() {
            return text;
        }

        @Override
        public String group(final String name) {
            return arguments.get(name);
        }
    }

    static void build(final ParseTree trigger, final MagicAbilityStore store) {
        final List<Part> parts = parts(trigger);
        if (parts.isEmpty()) {
            throw new ScriptParseException("unknown trigger \"" + trigger.getText() + "\"");
        }
        for (final Part part : parts) {
            part.addAbility(store);
        }
    }

    /** Returns the abilities for a trigger, empty if there is none for it. */
    static List<Part> parts(final ParseTree trigger) {
        if (trigger.child("time") != null) {
            return atTime(trigger);
        }
        if (trigger.child("chapters") != null) {
            return single(MagicAbility.Chapter, trigger, trigger.captures());
        }
        final ParseTree event = trigger.child("event");
        final ParseTree paid = trigger.child("paid");
        final String effect = trigger.capture("effect");

        final List<Part> parts;
        if (paid != null) {
            parts = isSelf(event, Verb.Enters) ?
                single((MagicAbility)paid.getLabel(), trigger, Collections.emptyMap()) :
                Collections.emptyList();
        } else if (event.getLabel() instanceof MagicAbility) {
            parts = single((MagicAbility)event.getLabel(), trigger, event.captures());
        } else if (event.getLabel() instanceof Player) {
            final ParseTree action = event.child("action");
            parts = single(((Action)action.getLabel()).getAbility((Player)event.getLabel()), trigger, action.captures());
        } else {
            final MagicAbility special = special(event, effect);
            parts = special != null ?
                single(special, trigger, Collections.emptyMap()) :
                permanentDoes(trigger, event);
        }
        for (final Part part : parts) {
            part.arguments.put("effect", effect);
        }
        return parts;
    }

    private static List<Part> atTime(final ParseTree trigger) {
        final ParseTree time = trigger.child("time");
        final MagicAbility ability = time.getLabel() != null ?
            (MagicAbility)time.getLabel() :
            ((Step)time.child("step").getLabel()).getAbility((Player)time.child("whose").getLabel());
        final String effect = trigger.capture("effect");
        final Matcher kinship = KINSHIP.matcher(effect);
        return ability == MagicAbility.YourUpkeepEffect && kinship.matches() ?
            single(MagicAbility.Kinship, trigger, Collections.singletonMap("effect", kinship.group("effect"))) :
            single(ability, trigger, Collections.singletonMap("effect", effect));
    }

    private static List<Part> single(final MagicAbility ability, final ParseTree trigger, final Map<String, String> arguments) {
        return ability == null ?
            Collections.emptyList() :
            Collections.singletonList(new Part(ability, trigger.getText(), new HashMap<>(arguments)));
    }

    /** abilities that include their effect */
    private static MagicAbility special(final ParseTree event, final String effect) {
        if (isSelf(event, Verb.Leaves) && RETURN_EXILED.matcher(effect).matches()) {
            return MagicAbility.LeavesReturnExile;
        } else if (isSelf(event, Verb.PutIntoGraveyardFromAnywhere) && effect.equalsIgnoreCase(SHUFFLE_GRAVEYARD)) {
            return MagicAbility.RecoverGraveyard;
        } else if (isSelf(event, Verb.PutIntoGraveyardFromAnywhere) && effect.equalsIgnoreCase(SHUFFLE_SELF)) {
            return MagicAbility.GraveyardToLibrary;
        } else {
            return null;
        }
    }

    private static boolean isSelf(final ParseTree event, final Verb verb) {
        return event.child("subject") != null &&
            event.child("subject").getLabel() == Subject.Self &&
            event.child("verb").getLabel() == verb &&
            event.child("verb2") == null;
    }

    private static List<Part> permanentDoes(final ParseTree trigger, final ParseTree event) {
        final ParseTree subject = event.child("subject");
        final ParseTree first = event.child("verb");
        final ParseTree second = event.child("verb2");
        if (second == null) {
            return permanentDoes(trigger, subject, first);
        }

        final Subject kind = (Subject)subject.getLabel();
        for (final Pair pair : Pair.values()) {
            if (pair.matches(kind, (Verb)first.getLabel(), (Verb)second.getLabel())) {
                return single(pair.ability, trigger, arguments(subject, second));
            }
        }
        // in "blocks or becomes blocked by a creature" the creature belongs to both verbs
        if (Arrays.asList(Verb.BecomesBlockedBy, Verb.BecomesBlockedByOneOrMore).contains(second.getLabel())) {
            return Collections.emptyList();
        }
        // otherwise it is the same as having an ability for each verb
        final List<Part> parts = new ArrayList<>();
        for (final ParseTree verb : Arrays.asList(first, second)) {
            final List<Part> part = permanentDoes(trigger, subject, verb);
            if (part.isEmpty()) {
                return part;
            }
            parts.addAll(part);
        }
        return parts;
    }

    private static List<Part> permanentDoes(final ParseTree trigger, final ParseTree subject, final ParseTree verb) {
        return single(((Verb)verb.getLabel()).getAbility((Subject)subject.getLabel()), trigger, arguments(subject, verb));
    }

    private static Map<String, String> arguments(final ParseTree subject, final ParseTree verb) {
        final Map<String, String> arguments = verb.captures();
        // "SN or another creature" has the creature as argument
        final String another = subject.capture("another");
        final String permanent = another != null ? another : subject.getText();
        if (verb.getLabel() == Verb.BecomesTarget) {
            arguments.put("wordrun2", permanent);
        } else {
            arguments.putIfAbsent("wordrun", permanent);
        }
        return arguments;
    }
}
