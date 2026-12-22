package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class CredentialStoreTest {
    private static final String SITE = "https://assimilate.gg";
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();
    private Path file;
    private CredentialStore store;

    @Before
    public void setup() {
        Path dir = folder.getRoot().toPath();
        file = dir.resolve("device.json");
        store = new CredentialStore(Filepath.Unchecked.getRooted(dir).join("device.json"), new Gson());
    }

    @Test
    public void everyCharacterKeepsItsOwnLink() throws Exception {
        store.save(SITE, "iron-token", "Spec Iron");
        store.save(SITE, "main-token", "Spec Main");
        assertEquals("iron-token", store.token(SITE, "spec iron"));
        assertEquals("main-token", store.token(SITE, "Spec Main"));
        assertEquals("", store.token(SITE, "Spec Alt"));
        assertEquals("", store.token("https://other.example", "Spec Iron"));
        store.save(SITE, "iron-again", "Spec Iron");
        assertEquals("iron-again", store.token(SITE, "Spec Iron"));
        store.remove(SITE, "Spec Main");
        assertEquals("", store.token(SITE, "Spec Main"));
        assertEquals("iron-again", store.token(SITE, "Spec Iron"));
        store.remove(SITE, "Spec Iron");
        assertFalse(Files.exists(file));
    }

    @Test
    public void linkFromOlderBuildSurvivesAddingAnother() throws Exception {
        write("{\"site\":\"https://assimilate.gg\",\"token\":\"old-token\",\"rsn\":\"Spec Iron\"}");
        assertEquals("old-token", store.token(SITE, "Spec Iron"));
        store.save(SITE, "main-token", "Spec Main");
        assertEquals("old-token", store.token(SITE, "Spec Iron"));
        assertEquals("main-token", store.token(SITE, "Spec Main"));
    }

    @Test
    public void damagedFileMeansNotLinked() throws Exception {
        for (String bad : new String[]{"", "not json", "[]", "{}", "{\"links\":[1,{\"rsn\":\"Spec Iron\"}]}"}) {
            write(bad);
            assertEquals(bad, "", store.token(SITE, "Spec Iron"));
        }
        store.save(SITE, "new-token", "Spec Iron");
        assertEquals("new-token", store.token(SITE, "Spec Iron"));
    }

    private void write(String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }
}
