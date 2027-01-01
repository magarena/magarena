package magic.cardBuilder.renderers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.cardBuilder.CardResource;
import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.IRenderableCard;
import magic.model.MagicType;

/** An enchantment that is also a creature or artifact has a frame with stars, as a token too. */
public class NyxTokenFrameTest {

    private static final List<String> TOKENS = Arrays.asList(
        "1/1 white Soldier enchantment creature token",
        "2/1 white Cleric enchantment creature token",
        "2/2 blue Bird enchantment creature token with flying",
        "2/2 black Zombie enchantment creature token",
        "3/1 red Elemental enchantment creature token with haste",
        "1/3 green Spider enchantment creature token with reach",
        "3/3 green Centaur enchantment creature token",
        "1/1 black and green Snake enchantment creature token with deathtouch",
        "white and black Spirit enchantment creature token",
        "3/3 colorless Golem enchantment artifact creature token"
    );

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Test
    public void hasAnotherFrameThanWithoutEnchantment() {
        for (final String name : TOKENS) {
            final IRenderableCard token = CardDefinitions.getToken(name);
            for (final boolean hasText : new boolean[] {false, true}) {
                assertFalse(name + ", text: " + hasText, Arrays.equals(
                    getPixels(Frame.getTokenFrameType(with(token, hasText, true))),
                    getPixels(Frame.getTokenFrameType(with(token, hasText, false)))
                ));
            }
        }
    }

    @Test
    public void allImagesExist() {
        assertEquals("", Arrays.stream(CardResource.values())
            .map(resource -> resource.path)
            .filter(path -> CardResource.class.getResource(path) == null)
            .collect(Collectors.joining("\n")));
    }

    @Test
    public void rendersTokens() {
        for (final String name : TOKENS) {
            assertNotNull(CardBuilder.getCardBuilderImage(CardDefinitions.getToken(name)));
        }
    }

    private static int[] getPixels(final BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    /** The same card, apart from whether it has text and is an enchantment. */
    private static IRenderableCard with(final IRenderableCard card, final boolean hasText, final boolean isEnchantment) {
        return (IRenderableCard) Proxy.newProxyInstance(
            IRenderableCard.class.getClassLoader(), new Class<?>[] {IRenderableCard.class},
            (proxy, method, args) -> {
                if (method.getName().equals("hasText")) {
                    return hasText;
                }
                if (!isEnchantment && method.getName().equals("hasType") && args[0] == MagicType.Enchantment) {
                    return false;
                }
                try {
                    final Object result = method.invoke(card, args);
                    if (!isEnchantment && method.getName().equals("getTypes")) {
                        final Set<Object> types = new HashSet<>((Set<?>) result);
                        types.remove(MagicType.Enchantment);
                        return types;
                    }
                    return result;
                } catch (final InvocationTargetException e) {
                    throw e.getCause();
                }
            }
        );
    }
}
