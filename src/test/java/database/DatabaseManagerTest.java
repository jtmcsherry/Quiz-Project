package database;

import org.junit.jupiter.api.*;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {
    private static DatabaseManager db;

    @BeforeAll
    static void setUp() throws Exception {
        db = DatabaseManager.getInstance();
    }

    @Test
    void testRegisterAndLogin() {
        String username = "testuser_" + System.currentTimeMillis();
        String hash = PasswordHasher.hash("testpass");

        assertTrue(db.registerUser(username, hash));
        assertEquals(hash, db.getPasswordHash(username));
    }

    @Test
    void testDuplicateUsername() {
        String username = "dupuser_" + System.currentTimeMillis();
        String hash = PasswordHasher.hash("pass");
        assertTrue(db.registerUser(username, hash));
        assertFalse(db.registerUser(username, PasswordHasher.hash("otherpass")));
    }

    @Test
    void testGetUserId() {
        String username = "iduser_" + System.currentTimeMillis();
        String hash = PasswordHasher.hash("pass");
        db.registerUser(username, hash);
        Integer id = db.getUserId(username);
        assertNotNull(id);
        assertTrue(id > 0);
    }

    @Test
    void testSaveAndGetStats() {
        String username = "statsuser_" + System.currentTimeMillis();
        db.registerUser(username, PasswordHasher.hash("pass"));
        Integer userId = db.getUserId(username);
        assertNotNull(userId);

        assertTrue(db.saveGameResult(userId, "math", "easy", 5, 10, 30));
        assertTrue(db.saveGameResult(userId, "science", "medium", 8, 10, 45));

        Map<String, Object> stats = db.getUserStats(userId);
        assertNotNull(stats);
        assertEquals(2, (int) stats.get("gamesPlayed"));
        assertTrue(stats.get("mostCommonSection").equals("math") || stats.get("mostCommonSection").equals("science"));
    }

    @Test
    void testGetStatsNoGames() {
        String username = "nogames_" + System.currentTimeMillis();
        db.registerUser(username, PasswordHasher.hash("pass"));
        Integer userId = db.getUserId(username);
        assertNotNull(userId);

        Map<String, Object> stats = db.getUserStats(userId);
        assertNotNull(stats);
        assertEquals(0, (int) stats.get("gamesPlayed"));
    }
}
