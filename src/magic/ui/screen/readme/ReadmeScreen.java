package magic.ui.screen.readme;

import magic.ui.mwidgets.MTextFileViewer;
import magic.ui.screen.HeaderFooterScreen;
import magic.utility.MagicFileSystem;

@SuppressWarnings("serial")
public class ReadmeScreen extends HeaderFooterScreen {

    private final MTextFileViewer mainView = new MTextFileViewer();

    public ReadmeScreen() {
        super("README");
        setDefaultProperties();
        setMainContent(mainView.component());
    }

    private void setDefaultProperties() {
        mainView.setTextFile(MagicFileSystem.INSTALL_PATH.resolve("README.txt"));
        mainView.setFileLinkVisible(false);
    }
}
