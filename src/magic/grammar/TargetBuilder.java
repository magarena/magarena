package magic.grammar;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import magic.exception.ScriptParseException;
import magic.model.MagicCard;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicCardFilterImpl;
import magic.model.target.MagicOtherPermanentTargetFilter;
import magic.model.target.MagicOtherTargetFilter;
import magic.model.target.MagicPermanentFilterImpl;
import magic.model.target.MagicStackFilterImpl;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetFilterImpl;
import magic.model.target.MagicTargetType;

/** Builds filters for descriptions such as "untapped Goblin you control" from the meaning of their parts. */
final class TargetBuilder {

    enum Form {
        Any,
        /** than the source */
        Other,
        /** than what is named */
        OtherThan
    }

    enum Kind {
        Permanent,
        Card,
        Spell,
        SpellOrAbility,
        PermanentOrPlayer
    }

    enum Location {
        YourGraveyard(MagicTargetType.Graveyard),
        OpponentsGraveyard(MagicTargetType.OpponentsGraveyard),
        AnyGraveyard(MagicTargetType.Graveyard, MagicTargetType.OpponentsGraveyard),
        YourHand(MagicTargetType.Hand),
        YourLibrary(MagicTargetType.Library);

        private final Set<MagicTargetType> types = EnumSet.noneOf(MagicTargetType.class);

        Location(final MagicTargetType... aTypes) {
            types.addAll(Arrays.asList(aTypes));
        }
    }

    private static final EarleyParser ONE = new EarleyParser(AbilityGrammar.getGrammar(), DescriptionGrammar.START);
    private static final EarleyParser SEVERAL = new EarleyParser(AbilityGrammar.getGrammar(), DescriptionGrammar.SEVERAL);

    // the same descriptions are used by many cards, and by a cost each time it is paid
    private static final Map<String, MagicTargetFilter<?>> BUILT = new ConcurrentHashMap<>();

    private TargetBuilder() {}

    /** Throws ScriptParseException if the text is not the description of a target, or is ambiguous. */
    static MagicTargetFilter<?> buildOrThrow(final String text) {
        return BUILT.computeIfAbsent(text, TargetBuilder::build);
    }

    /** Likewise if it describes another type of target than the given ones, which have to be those of T. */
    @SuppressWarnings("unchecked")
    static <T extends MagicTarget> MagicTargetFilter<T> buildOrThrow(final String text, final MagicTargetType... types) {
        final MagicTargetFilter<?> filter = buildOrThrow(text);
        for (final MagicTargetType type : MagicTargetType.values()) {
            if (filter.acceptType(type) && !Arrays.asList(types).contains(type)) {
                throw new ScriptParseException("\"" + text + "\" describes " + type + " instead of " + Arrays.toString(types));
            }
        }
        return (MagicTargetFilter<T>)filter;
    }

    /** every filter so far by its description */
    static Map<String, MagicTargetFilter<?>> getBuilt() {
        return BUILT;
    }

    private static MagicTargetFilter<?> build(final String text) {
        final List<ParseTree> trees = ReferenceResolver.resolve(parse(text));
        if (trees.size() != 1) {
            throw new ScriptParseException((trees.isEmpty() ? "unknown" : "ambiguous") + " description \"" + text + "\"");
        }
        final ParseTree tree = trees.get(0);
        if (tree.getLabel() instanceof MagicTargetFilter) {
            return (MagicTargetFilter<?>)tree.getLabel();
        }
        return tree.getLabel() == Form.OtherThan ?
            otherThan(permanent(tree.child("is")), tree.child("except")) :
            build(tree.child("described"), tree.getLabel() == Form.Other);
    }

    /** Of one or of several, for which the filter is the same. So if it can be either, as with "Merfolk", it does not matter which. */
    static List<ParseTree> parse(final String text) {
        final List<ParseTree> one = parseOne(text);
        return one.isEmpty() ? parseSeveral(text) : one;
    }

    static List<ParseTree> parseOne(final String text) {
        return ONE.parse(text);
    }

    static List<ParseTree> parseSeveral(final String text) {
        return SEVERAL.parse(text);
    }

    private static MagicTargetFilter<?> build(final ParseTree described, final boolean isOther) {
        if (described.getLabel() instanceof MagicTargetFilter) {
            return other((MagicTargetFilter<?>)described.getLabel(), isOther);
        }
        final ParseTree is = described.child("is");
        switch ((Kind)described.getLabel()) {
            case Permanent: {
                final MagicPermanentFilterImpl filter = permanent(is);
                return isOther ? new MagicOtherPermanentTargetFilter(filter) : filter;
            }
            case Card:
                return other(card(describe(is), ((Location)described.child("from").getLabel()).types), isOther);
            case Spell:
                return other(spell(describe(is)), isOther);
            case SpellOrAbility:
                return other((MagicTargetFilter<?>)is.getLabel(), isOther);
            case PermanentOrPlayer:
                return other(permanentOrPlayer(describe(is)), isOther);
            default:
                throw new IllegalArgumentException("unknown kind " + described);
        }
    }

    @SuppressWarnings("unchecked")
    private static MagicTargetFilter<?> other(final MagicTargetFilter<?> filter, final boolean isOther) {
        return isOther ? new MagicOtherTargetFilter((MagicTargetFilter<MagicTarget>)filter) : filter;
    }

    private static MagicPermanentFilterImpl otherThan(final MagicPermanentFilterImpl filter, final ParseTree except) {
        if (except.getText().equalsIgnoreCase("sn")) {
            return new MagicOtherPermanentTargetFilter(filter);
        }
        final MagicPermanentFilterImpl excepted = permanent(except);
        return permanent((source, player, target) ->
            filter.accept(source, player, (MagicPermanent)target) && !excepted.accept(source, player, (MagicPermanent)target)
        );
    }

    /** What the tree says about a target. */
    static Description describe(final ParseTree tree) {
        if (tree.getLabel() != null) {
            return ((Quality)tree.getLabel()).describe(tree);
        }
        final Map<String, ParseTree> parts = tree.children();
        if (parts.isEmpty()) {
            return Quality.ofWord(tree.getText());
        }
        return parts.values().stream().map(TargetBuilder::describe).reduce(Description::and).get();
    }

    static Description either(final ParseTree tree) {
        final Description any = tree.children().values().stream().map(TargetBuilder::describe).reduce(Description::or).get();
        final ParseTree first = withoutWrapper(tree.child("is"));
        final ParseTree second = withoutWrapper(tree.child("or"));
        final ParseTree shared = getSharedNoun(first, second);
        if (shared != null) {
            return any.and(describe(shared));
        }
        final ParseTree state = getSharedState(first, second);
        return state == null ? any : any.and(describe(state));
    }

    /** the part itself if a rule adds nothing to it */
    private static ParseTree withoutWrapper(final ParseTree tree) {
        ParseTree part = tree;
        while (part.getLabel() == null && part.child("is") != null && part.children().size() == 1) {
            part = part.child("is");
        }
        return part;
    }

    /** the noun in "Elf or Soldier creature", which is also about the first word */
    private static ParseTree getSharedNoun(final ParseTree first, final ParseTree second) {
        final boolean isSubType = first.child("head") != null && first.child("adjectives") == null && first.child("head").child("subtype") != null;
        final ParseTree adjectives = second.child("adjectives");
        return isSubType && adjectives != null && adjectives.child("others") == null && adjectives.child("is").child("subtype") != null
            ? second.child("head").child("noun")
            : null;
    }

    /** the adjective in "attacking Wolf or Werewolf", which is also about the second word, or about all others of a list */
    private static ParseTree getSharedState(final ParseTree first, final ParseTree second) {
        ParseTree adjectives = first.child("adjectives");
        if (adjectives == null || !areOnlyNouns(second)) {
            return null;
        }
        while (adjectives.child("others") != null) {
            adjectives = adjectives.child("others");
        }
        return adjectives.getText().toLowerCase().matches("(un)?tapped|attacking|blocking|attacking or blocking") ? adjectives : null;
    }

    private static boolean areOnlyNouns(final ParseTree tree) {
        if (tree.getLabel() == Quality.EITHER) {
            return areOnlyNouns(withoutWrapper(tree.child("is"))) && areOnlyNouns(withoutWrapper(tree.child("or")));
        }
        return tree.child("head") != null && tree.child("adjectives") == null;
    }

    /** "enchanted creature" is what the source is attached to, unless it is qualified: then it is any creature with an Aura. */
    private static MagicPermanentFilterImpl permanent(final ParseTree tree) {
        switch (tree.getText().toLowerCase()) {
            case "enchanted permanent":
            case "enchanted wall":
            case "enchanted mountain":
                return MagicTargetFilterFactory.ENCHANTED_PERMANENT;
            case "enchanted artifact":
                return MagicTargetFilterFactory.ENCHANTED_ARTIFACT;
            case "enchanted creature":
                return MagicTargetFilterFactory.ENCHANTED_CREATURE;
            case "enchanted land":
                return MagicTargetFilterFactory.ENCHANTED_LAND;
            case "equipped creature":
                return MagicTargetFilterFactory.EQUIPPED_CREATURE;
            default:
                return permanent(describe(tree));
        }
    }

    private static MagicPermanentFilterImpl permanent(final Description description) {
        return new MagicPermanentFilterImpl() {
            @Override
            public boolean accept(final MagicSource source, final MagicPlayer player, final MagicPermanent target) {
                return description.fits(source, player, target);
            }
        };
    }

    private static MagicCardFilterImpl card(final Description description, final Set<MagicTargetType> locations) {
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source, final MagicPlayer player, final MagicCard target) {
                return description.fits(source, player, target);
            }
            @Override
            public boolean acceptType(final MagicTargetType targetType) {
                return locations.contains(targetType);
            }
        };
    }

    private static MagicStackFilterImpl spell(final Description description) {
        return new MagicStackFilterImpl() {
            @Override
            public boolean accept(final MagicSource source, final MagicPlayer player, final MagicItemOnStack target) {
                return description.fits(source, player, target);
            }
        };
    }

    private static MagicTargetFilterImpl permanentOrPlayer(final Description permanent) {
        return new MagicTargetFilterImpl() {
            @Override
            public boolean accept(final MagicSource source, final MagicPlayer player, final MagicTarget target) {
                return target.isPlayer() || (target.isPermanent() && permanent.fits(source, player, target));
            }
            @Override
            public boolean acceptType(final MagicTargetType targetType) {
                return targetType == MagicTargetType.Permanent || targetType == MagicTargetType.Player;
            }
        };
    }
}
