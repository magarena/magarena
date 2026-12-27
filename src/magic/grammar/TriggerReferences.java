package magic.grammar;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;

/** What RN is for each trigger, which is what "that creature" or "that player" can be about besides a target. */
final class TriggerReferences {

    /** What RN is for the triggers of an ability, not present if it is not known here. */
    private static final Map<MagicAbility, Set<Reference>> KNOWN = new EnumMap<>(MagicAbility.class);
    static {
        known(EnumSet.of(Reference.Player),
            MagicAbility.EachUpkeepEffect, MagicAbility.OppUpkeepEffect,
            MagicAbility.EachDrawStepEffect, MagicAbility.YourDrawStepEffect, MagicAbility.OppDrawStepEffect,
            MagicAbility.EndStepEffect,
            MagicAbility.YouCastSpellEffect, MagicAbility.OpponentCastSpellEffect, MagicAbility.PlayerCastSpellEffect,
            MagicAbility.WhenDrawCard, MagicAbility.WhenOppDrawCard, MagicAbility.WhenPlayerDrawCard,
            MagicAbility.WheneverOpponentDiscard, MagicAbility.WheneverPlayerDiscard, MagicAbility.WheneverYouCycleOrDiscard
        );
        known(EnumSet.of(Reference.Permanent),
            MagicAbility.OtherEntersEffect, MagicAbility.SelfOrAnotherEntersEffect,
            MagicAbility.OtherYouControlEntersEffect, MagicAbility.SelfOrAnotherYouControlEntersEffect,
            MagicAbility.OtherOppControlEntersEffect,
            MagicAbility.LeavesEffect, MagicAbility.SelfOrAnotherLeavesEffect,
            MagicAbility.OtherDiesEffect, MagicAbility.SelfOrAnotherDiesEffect,
            MagicAbility.AnyAttacksEffect, MagicAbility.AnyAttacksAloneEffect, MagicAbility.AnyAttacksYouEffect,
            MagicAbility.AnyAttacksNotBlockedEffect,
            MagicAbility.CreatureBlocksEffect, MagicAbility.BlocksCreatureEffect,
            MagicAbility.BecomesBlockedEffect, MagicAbility.BecomesBlockedByEffect,
            MagicAbility.DamageToAny, MagicAbility.DamageToYou, MagicAbility.DealtDamage,
            MagicAbility.AnyTappedEffect, MagicAbility.UntappedEffect, MagicAbility.WhenTargeted, MagicAbility.WhenOtherFaceUpEffect,
            MagicAbility.YouSacrificeEffect, MagicAbility.PlayerSacrificeEffect,
            MagicAbility.BlocksOrBlockedEffect, MagicAbility.BlocksOrBlockedByEffect, MagicAbility.CreatureAttacksOrBlocksEffect,
            MagicAbility.WhenTransform
        );
        // only one of them, depending on what is dealt damage
        known(EnumSet.of(Reference.Player, Reference.Permanent), MagicAbility.DamageToTarget);
        known(EnumSet.of(Reference.Spell), MagicAbility.WhenSNTargeted, MagicAbility.WhenYouTargeted);
        known(EnumSet.of(Reference.PayedCost),
            MagicAbility.EntersEffect, MagicAbility.EntersKickedEffect, MagicAbility.EntersSurgeEffect, MagicAbility.EntersSpectacleEffect
        );
        known(EnumSet.noneOf(Reference.class),
            MagicAbility.YourUpkeepEffect, MagicAbility.YourEndStepEffect, MagicAbility.BeginCombatEffect, MagicAbility.EndCombatEffect,
            MagicAbility.HeroicEffect, MagicAbility.BattalionEffect, MagicAbility.WhenGainLife, MagicAbility.CycleEffect,
            MagicAbility.CycleOtherEffect, MagicAbility.Chapter, MagicAbility.YouCastSN,
            MagicAbility.WhenYouScry, MagicAbility.WhenYouSurveil, MagicAbility.WhenConditionEffect,
            // a permanent does something, but the trigger does not tell which one
            MagicAbility.WhenMonstrous, MagicAbility.WhenRenowned, MagicAbility.WhenExploit, MagicAbility.WhenTrigger,
            MagicAbility.ExploreTrigger, MagicAbility.WhenACounterIsPutOnPermanent,
            MagicAbility.WhenOneOrMoreCountersArePutOnPermanent, MagicAbility.WhenYouPutOneOrMoreCountersOnPermanent,
            // has two triggers, for which RN is not the same
            MagicAbility.EntersDiesEffect, MagicAbility.EntersAttackEffect, MagicAbility.HauntAbility,
            MagicAbility.BlocksOrBecomesBlockedByOneOrMoreEffect,
            // the effect is done by something else
            MagicAbility.HauntSpell, MagicAbility.Kinship,
            MagicAbility.LeavesReturnExile, MagicAbility.RecoverGraveyard, MagicAbility.GraveyardToLibrary
        );
    }

    private TriggerReferences() {}

    private static void known(final Set<Reference> references, final MagicAbility... abilities) {
        for (final MagicAbility ability : abilities) {
            KNOWN.put(ability, references);
        }
    }

    /** Null if it is not known here what RN is. */
    static Set<Reference> get(final MagicAbility ability) {
        return KNOWN.get(ability);
    }

    /** Null if it is not known here what RN is. */
    static Set<Reference> get(final TriggerBuilder.Part part) {
        if (part.getAbility() == MagicAbility.DamageToTarget) {
            return EnumSet.of(part.group("wordrun2").matches("(?i)a player|an opponent|defending player") ? Reference.Player : Reference.Permanent);
        }
        return get(part.getAbility());
    }

    /** What RN is for every ability of a trigger, null if it is not known. */
    static Set<Reference> get(final ParseTree trigger) {
        Set<Reference> known = null;
        for (final TriggerBuilder.Part part : TriggerBuilder.parts(trigger)) {
            final Set<Reference> references = get(part);
            if (references == null) {
                return null;
            }
            if (known == null) {
                known = EnumSet.copyOf(references);
            } else {
                known.retainAll(references);
            }
        }
        return known;
    }

    static void require(final Reference reference, final Set<Reference> known, final String text) {
        if (!known.contains(reference)) {
            throw new ScriptParseException(
                "RN has to be a " + reference.name().toLowerCase() + " here, but for this trigger it is " +
                (known.isEmpty() ? "nothing" : known.toString()) + " in \"" + text + "\""
            );
        }
    }
}
