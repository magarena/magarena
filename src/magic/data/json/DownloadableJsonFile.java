package magic.data.json;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.MalformedURLException;

import magic.data.DownloadableFile;
import magic.utility.FileIO;

public class DownloadableJsonFile extends DownloadableFile {

    public DownloadableJsonFile(final String url, final File jsonFile) throws MalformedURLException {
        super(jsonFile, FileIO.toUrl(url));
    }

    public static String getJsonString(final File jsonFile) throws IOException {
        try (final BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(jsonFile), "UTF8"))) {
            StringBuilder sb = new StringBuilder();
            String line = br.readLine();
            while (line != null) {
                sb.append(line);
                sb.append("\n");
                line = br.readLine();
            }
            return sb.toString();
        }
    }

}
