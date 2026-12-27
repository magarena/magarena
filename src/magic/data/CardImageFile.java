package magic.data;

import java.net.MalformedURLException;

import magic.model.IRenderableCard;
import magic.model.MagicCardDefinition;
import magic.utility.FileIO;
import magic.utility.MagicFileSystem;

public class CardImageFile extends DownloadableFile {

    private final MagicCardDefinition card;

    public CardImageFile(IRenderableCard face) throws MalformedURLException {
        super(
            MagicFileSystem.getPrintedCardImage(face),
            FileIO.toUrl(face.getImageUrl())
        );
        this.card = face.getCardDefinition();
    }

    public CardImageFile(final MagicCardDefinition aCard) throws MalformedURLException {
        super(
            MagicFileSystem.getPrintedCardImage(aCard),
            FileIO.toUrl(aCard.getImageURL())
        );
        this.card = aCard;
    }

    public String getCardName() {
        return card.getDistinctName();
    }

    public MagicCardDefinition getCard() {
        return card;
    }

}
