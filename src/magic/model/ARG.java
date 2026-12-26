package magic.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;

import magic.data.EnglishToInt;
import magic.data.RomanToInt;
import magic.model.action.MagicPermanentAction;
import magic.model.action.MagicPlayMod;
import magic.model.event.MagicEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetHint;

public class ARG {
    public static final String COLON = "\\s*:\\s*";

    public static final String CHOICE = "(?<choice>(a|an|another|target) [^\\.]+?)";
    public static final String TARGET_CONTROLS = "(?<tpgroup>[^\\.]* (?<tpchoice>target (player|opponent)) controls)";
    public static final String CARD   = "(?<choice>[^\\.]* card [^\\.]+?)";
    public static final String THING = "(permanent|creature|artifact|land|spell or ability|spell|ability)";
    public static final String PLAYER = "(player|opponent)";
    public static final String EVENQUOTES = "(?=([^\"]*'[^\"]*')*[^\"]*$)";
    public static final String CARDTYPE   = "(?<cardtype>(creature|artifact|land|enchantment|conspiracy|instant|phenomenon|plane|planeswalker|scheme|sorcery|tribal|vanguard))";

    public static final String ENERGY = "(?<energy>(\\{E\\})+)";
    public static int energy(final Matcher m) {
        return energy(RuleMatch.of(m));
    }
    public static int energy(final RuleMatch m) {
        return m.group("energy").length() / 3;
    }

    public static final String NUMBER = "(?<number>[0-9]+)";
    public static int number(final Matcher m) {
        return number(RuleMatch.of(m));
    }
    public static int number(final RuleMatch m) {
        if (m.group("number") == null) {
            return 1;
        } else {
            return Integer.parseInt(m.group("number"));
        }
    }

    public static final String NUMBER2 = "(?<number2>[0-9]+)";
    public static int number2(final Matcher m) {
        return number2(RuleMatch.of(m));
    }
    public static int number2(final RuleMatch m) {
        if (m.group("number2") == null) {
            return 1;
        } else {
            return Integer.parseInt(m.group("number2"));
        }
    }

    public static final String AMOUNT = "(?<amount>(a|an|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|twenty|x|[0-9]+))";
    public static int amount(final Matcher m) {
        return amount(RuleMatch.of(m));
    }
    public static int amount(final RuleMatch m) {
        return EnglishToInt.convert(m.group("amount"));
    }
    public static MagicAmount amountObj(final RuleMatch m) {
        return m.amount(m.group("amount"));
    }

    public static MagicType cardType(final RuleMatch m) {
        return MagicType.getType(m.group("cardtype"));
    }

    public static final String AMOUNT2 = "(?<amount2>[^ ]+?)";
    public static int amount2(final RuleMatch m) {
        return EnglishToInt.convert(m.group("amount2"));
    }
    public static MagicAmount amount2Obj(final RuleMatch m) {
        return m.amount(m.group("amount2"));
    }

    public static final String EACH = "( |, )?((for each|equal to|where X is) " + ARG.WORDRUN + ")?";
    public static MagicAmount each(final RuleMatch m) {
        return m.amount(ARG.wordrun(m));
    }

    public static final String COST = "(?<cost>.+)";
    public static final String MAY_COST = "(?<cost>(?!search|draw|exile).+)";
    public static String cost(final Matcher m) {
        return cost(RuleMatch.of(m));
    }
    public static String cost(final RuleMatch m) {
        return m.group("cost");
    }

    public static final String COLOR = "(?<color>[^ ]+)";
    public static MagicColor color(final Matcher m) {
        return color(RuleMatch.of(m));
    }
    public static MagicColor color(final RuleMatch m) {
        return MagicColor.getColor(m.group("color"));
    }

    public static final String EFFECT = "(?<effect>.+)";
    public static String effect(final Matcher m) {
        return effect(RuleMatch.of(m));
    }
    public static String effect(final RuleMatch m) {
        return m.group("effect");
    }

    public static final String ANY = "(?<any>.+)";
    public static String any(final Matcher m) {
        return any(RuleMatch.of(m));
    }
    public static String any(final RuleMatch m) {
        return m.group("any");
    }

    public static final String MANA = "(?<mana>[^\\.]+)";
    public static String mana(final Matcher m) {
        return mana(RuleMatch.of(m));
    }
    public static String mana(final RuleMatch m) {
        return m.group("mana");
    }

    public static final String MANACOST = "(?<manacost>(\\{[A-Z\\d/]+\\})+)";
    public static String manacost(final Matcher m) {
        return manacost(RuleMatch.of(m));
    }
    public static String manacost(final RuleMatch m) {
        return m.group("manacost");
    }

    public static final String WORD1 = "(?<word1>[^ ]+)";
    public static String word1(final Matcher m) {
        return word1(RuleMatch.of(m));
    }
    public static String word1(final RuleMatch m) {
        return m.group("word1");
    }

    public static final String WORD2 = "(?<word2>[^ ]+)";
    public static String word2(final Matcher m) {
        return word2(RuleMatch.of(m));
    }
    public static String word2(final RuleMatch m) {
        return m.group("word2");
    }

    public static final String WORDRUN = "(?<wordrun>[^\\.\"]+?)";
    public static String wordrun(final Matcher m) {
        return wordrun(RuleMatch.of(m));
    }
    public static String wordrun(final RuleMatch m) {
        return m.group("wordrun");
    }

    public static final String WORDRUN2 = "(?<wordrun2>[^\\.\"]+?)";
    public static String wordrun2(final Matcher m) {
        return wordrun2(RuleMatch.of(m));
    }
    public static String wordrun2(final RuleMatch m) {
        return m.group("wordrun2");
    }

    public static final String COND = "(?<cond>[^,\\.\"]+)";
    public static String cond(final Matcher m) {
        return cond(RuleMatch.of(m));
    }
    public static String cond(final RuleMatch m) {
        return m.group("cond");
    }

    // what power and toughness are
    public static final String BASE_PT = ptGroup("pt", "[0-9]+");
    public static final String BASE_PT2 = ptGroup("pt2", "[0-9]+");
    // how they change because of a static ability
    public static final String PT = ptGroup("pt", "[+-][0-9]+");
    public static final String XPT = ptGroup("pt", "[+-][X0]+");
    // how they change because of an effect
    public static final String INCREASE = ptGroup("pt", "[X0-9+]+");
    public static final String DECREASE = ptGroup("pt", "[X0-9-]+");
    public static final String CHANGE = ptGroup("pt", "[X0-9+-]+");
    private static String ptGroup(final String name, final String amount) {
        return "(?<" + name + ">" + amount + "/" + amount + ")";
    }
    public static int[] pt(final Matcher m) {
        return pt(RuleMatch.of(m));
    }
    public static int[] pt(final RuleMatch m) {
        final String[] pt = m.group("pt").replace("+","").split("/");
        return new int[]{Integer.parseInt(pt[0]), Integer.parseInt(pt[1])};
    }
    public static String[] ptStr(final Matcher m) {
        return ptStr(RuleMatch.of(m));
    }
    public static String[] ptStr(final RuleMatch m) {
        return m.group("pt").replace("+","").split("/");
    }
    public static MagicPowerToughness mpt(final Matcher m) {
        return mpt(RuleMatch.of(m));
    }
    public static MagicPowerToughness mpt(final RuleMatch m) {
        final String[] pt = m.group("pt").replace("+","").split("/");
        return new MagicPowerToughness(Integer.parseInt(pt[0]), Integer.parseInt(pt[1]));
    }

    public static final String MODS = "(\\.|,)?( )?(?<mods>.+?)??";
    public static List<MagicPermanentAction> mods(final RuleMatch m) {
        return MagicPlayMod.build(m.group("mods"));
    }

    public static final String IT = "((?<rn>rn)|(?<sn>sn))";
    public static Function<MagicEvent, MagicPermanent> itPermanent(final RuleMatch m) {
        if (m.group("rn") != null) {
            return MagicEvent::getRefPermanent;
        } else {
            return MagicEvent::getPermanent;
        }
    }
    public static Function<MagicEvent, MagicSource> itSource(final RuleMatch m) {
        if (m.group("rn") != null) {
            return MagicEvent::getRefSource;
        } else {
            return MagicEvent::getSource;
        }
    }

    public static final String YOU = "((?<rn>(rn))|(?<pn>(pn||you)))";
    public static MagicTarget youTarget(final MagicEvent event, final RuleMatch m) {
        if (m.group("rn") != null) {
            return event.getRefTarget();
        } else {
            return event.getPlayer();
        }
    }
    public static MagicPlayer youPlayer(final MagicEvent event, final RuleMatch m) {
        if (m.group("rn") != null) {
            return event.getRefPlayer();
        } else {
            return event.getPlayer();
        }
    }

    private static final String TNC = "(that [^ ]+'s|its) controller( or that player)?";
    public static final String PLAYERS = "((?<rnc>rn's controller)|(?<tnc>" + TNC + ")|(?<rn>rn)|(?<pn>(pn||you))|" + CHOICE + "|(?<group>[^\\.]+?))";
    public static Function<MagicEvent, List<MagicPlayer>> players(final RuleMatch m) {
        if (m.group("rnc") != null) {
            return event -> Collections.singletonList(event.getRefObject().getController());
        } else if (m.group("tnc") != null) {
            return event -> event.listTargetController();
        } else if (m.group("rn") != null) {
            return event -> Collections.singletonList(event.getRefPlayer());
        } else if (m.group("pn") != null) {
            return event -> Collections.singletonList(event.getPlayer());
        } else if (m.group("choice") != null) {
            return event -> event.listTargetPlayer();
        } else {
            final MagicTargetFilter<MagicPlayer> filter = playersParse(m);
            return filter::filter;
        }
    }

    public static MagicTargetFilter<MagicPlayer> playersParse(final RuleMatch m) {
        if (m.group("group") != null) {
            return m.players(m.group("group"));
        } else {
            return MagicTargetFilterFactory.PLAYER;
        }
    }

    public static final String PERMANENTS = "((?<rn>rn)|(?<sn>sn)|" + CHOICE + "|" + TARGET_CONTROLS + "|(?<group>[^\\.]+?))";
    public static Function<MagicEvent, List<MagicPermanent>> permanents(final RuleMatch m) {
        if (m.group("rn") != null) {
            return event -> Collections.singletonList(event.getRefPermanent());
        } else if (m.group("sn") != null) {
            return event -> Collections.singletonList(event.getPermanent());
        } else if (m.group("choice") != null) {
            return event -> event.listTargetPermanent();
        } else if (m.group("tpchoice") != null) {
            final MagicTargetFilter<MagicPermanent> filter = permanentsParse(m);
            return event -> filter.filter(event.getSource(), event.listTargetPlayer().get(0), MagicTargetHint.None);
        } else {
            final MagicTargetFilter<MagicPermanent> filter = permanentsParse(m);
            return filter::filter;
        }
    }

    public static MagicTargetFilter<MagicPermanent> permanentsParse(final RuleMatch m) {
        if (m.group("group") != null) {
            return m.permanents(m.group("group"));
        } else if (m.group("tpgroup") != null) {
            return m.permanents(m.group("tpgroup").replaceFirst("target (player|opponent) controls", "you control"));
        } else {
            return MagicTargetFilterFactory.ANY;
        }
    }

    public static final String TARGETS = "((?<rnc1>rn's controller)|(?<tnc1>" + TNC + ")|(?<rn1>rn)|(?<sn1>sn)|(?<pn1>(pn||you))|" + CHOICE + "|(?<group1>[^\\.]+?))";
    public static Function<MagicEvent, List<? extends MagicTarget>> targets(final RuleMatch m) {
        if (m.group("rnc1") != null) {
            return event -> Collections.singletonList(event.getRefObject().getController());
        } else if (m.group("tnc1") != null) {
            return event -> event.listTargetController();
        } else if (m.group("rn1") != null) {
            return event -> Collections.singletonList(event.getRefTarget());
        } else if (m.group("pn1") != null) {
            return event -> Collections.singletonList(event.getPlayer());
        } else if (m.group("sn1") != null) {
            return event -> Collections.singletonList(event.getPermanent());
        } else if (m.group("choice") != null) {
            return event -> event.listTarget();
        } else {
            final MagicTargetFilter<MagicTarget> filter = targetsParse(m);
            return filter::filter;
        }
    }

    public static MagicTargetFilter<MagicTarget> targetsParse(final RuleMatch m) {
        if (m.group("group1") != null) {
            return m.targets(m.group("group1"));
        } else {
            return MagicTargetFilterFactory.ONE;
        }
    }

    public static final String TARGETS2 = "((?<tnc2>" + TNC + ")|(?<rn2>rn)|(?<sn2>sn)|(?<pn2>(pn||you))|(?<group2>[^\\.]+?))";
    public static Function<MagicEvent, List<? extends MagicTarget>> targets2(final RuleMatch m) {
        if (m.group("tnc2") != null) {
            return event -> event.listTargetController();
        } else if (m.group("rn2") != null) {
            return event -> Collections.singletonList(event.getRefTarget());
        } else if (m.group("pn2") != null) {
            return event -> Collections.singletonList(event.getPlayer());
        } else if (m.group("sn2") != null) {
            return event -> Collections.singletonList(event.getPermanent());
        } else {
            final MagicTargetFilter<MagicTarget> filter = targets2Parse(m);
            return filter::filter;
        }
    }

    public static MagicTargetFilter<MagicTarget> targets2Parse(final RuleMatch m) {
        if (m.group("group2") != null) {
            return m.targets(m.group("group2"));
        } else {
            return MagicTargetFilterFactory.ONE;
        }
    }

    public static final String GRAVEYARD_CARDS = "((?<choice>[^\\.]* card [^\\.]+? graveyard)|(?<group>[^\\.]* cards [^\\.]+? graveyard))";
    public static final String CARDS = "((?<choice>[^\\.]* card [^\\.]+?)|(?<group>[^\\.]* cards [^\\.]+?))";
    public static String cardsText(final RuleMatch m) {
        if (m.group("choice") != null) {
            return m.group("choice");
        } else {
            return m.group("group");
        }
    }

    public static Function<MagicEvent, List<MagicCard>> cards(final RuleMatch m) {
        if (m.group("choice") != null) {
            return event -> event.listTargetCard();
        } else {
            final MagicTargetFilter<MagicCard> filter = cardsParse(m);
            return filter::filter;
        }
    }

    public static MagicTargetFilter<MagicCard> cardsParse(final RuleMatch m) {
        if (m.group("group") != null) {
            return m.cards(m.group("group"));
        } else {
            return MagicTargetFilterFactory.CARD_FROM_HAND;
        }
    }

    public static final String ITEMS = "((?<rn>rn)|(?<sn>sn)|" + CHOICE + "|(?<group>[^\\.]+?))";
    public static Function<MagicEvent, List<MagicItemOnStack>> items(final RuleMatch m) {
        if (m.group("rn") != null) {
            return event -> Collections.singletonList(event.getRefItemOnStack());
        } else if (m.group("sn") != null) {
            return event -> Collections.singletonList(event.getItemOnStack());
        } else if (m.group("choice") != null) {
            return event -> event.listTargetItem();
        } else {
            final MagicTargetFilter<MagicItemOnStack> filter = itemsParse(m);
            return filter::filter;
        }
    }

    public static MagicTargetFilter<MagicItemOnStack> itemsParse(final RuleMatch m) {
        if (m.group("group") != null) {
            return m.itemsOnStack(m.group("group"));
        } else {
            return MagicTargetFilterFactory.SPELL_OR_ABILITY;
        }
    }

    public static final String CHAPTERS = "(?<chapters>I+(, I+)*)";
    public static int[] chapters(final Matcher m) {
        return chapters(RuleMatch.of(m));
    }
    public static int[] chapters(final RuleMatch m) {
        final String[] chapters = m.group("chapters").split(", ");
        return Arrays.stream(chapters).mapToInt(RomanToInt::convert).toArray();
    }

}
