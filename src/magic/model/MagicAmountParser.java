package magic.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.data.EnglishToInt;
import magic.grammar.RulesText;

public enum MagicAmountParser {

    YourLife("your life total") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.LifeTotal;
        }
    },
    Domain("basic land type(s)? among lands you control") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.Domain;
        }
    },
    Devotion("your devotion to " + ARG.COLOR) {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.Devotion(ARG.color(arg));
        }
    },
    Equipment("Equipment attached to (it|SN)") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.Equipment;
        }
    },
    Aura("Aura attached to (it|SN)") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.Aura;
        }
    },
    ItsPower("(its|SN's) power") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.SN_Power;
        }
    },
    ItsToughness("(its|SN's) toughness") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.SN_Toughness;
        }
    },
    RNsPower("RN's power") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.RN_Power;
        }
    },
    AllCounterOnSN("counter(s)? on (it|SN)") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.AllCountersOnSource;
        }
    },
    CounterOnSN(ARG.WORD1 + " counter(s)? on (it|SN)") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.CounterOnSource(
                MagicCounterType.getCounterRaw(ARG.word1(arg))
            );
        }
    },
    ColorOnPerms("color among permanents you control") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.ColorsOnPerms;
        }
    },
    ExperienceCounter("experience counters you have") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.CountersOnController(MagicCounterType.Experience);
        }
    },
    GreatestPower("the greatest power among creatures you control") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.GreatestPower;
        }
    },
    HighestCMCPermanentsYouControl("the highest converted mana cost among permanents you control") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.HighestCMCPermanentsYouControl;
        }
    },
    CardsInHand("card(s)? in your hand") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.CardsInHand;
        }
    },
    CardsInGraveyard("card(s)? in your graveyard") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.CardsInGraveyard;
        }
    },
    CardsInAllGraveyards("card(s)? in all graveyards") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.CardsInAllGraveyards;
        }
    },
    XCost("x") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.XCost;
        }
    },
    NegXCost("-x") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.NegXCost;
        }
    },
    Player("player") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.Constant(2);
        }
    },
    Number("[^ ]+") {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.Constant(EnglishToInt.convert(arg.group()));
        }
    },
    FromFilter(ARG.ANY) {
        @Override
        public MagicAmount toAmount(final Matcher arg) {
            return MagicAmountFactory.FromFilter(
                RulesText.REGEX.targets(ARG.any(arg))
            );
        }
    };

    private final Pattern pattern;

    private MagicAmountParser(final String regex) {
        pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }

    public Matcher matcher(final String rule) {
        return pattern.matcher(rule);
    }

    public abstract MagicAmount toAmount(final Matcher arg);

    public static final int getXSign(final String text, final int X) {
        if (text.equalsIgnoreCase("x")) {
            return X;
        } else if (text.equalsIgnoreCase("-x")) {
            return -X;
        } else {
            return EnglishToInt.convert(text);
        }
    }

    public static final MagicAmount build(final String text) {
        return RulesText.parser().amount(text);
    }
}
