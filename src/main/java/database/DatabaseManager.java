package database;

import java.sql.*;
import java.util.*;

public class DatabaseManager {
    private static DatabaseManager instance;
    private final Connection connection;

    private DatabaseManager() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite:quiz.db");
        createTables();
    }

    public static synchronized DatabaseManager getInstance() throws SQLException {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    private void createTables() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT UNIQUE NOT NULL,
                    password_hash TEXT NOT NULL,
                    created_at TEXT DEFAULT CURRENT_TIMESTAMP
                )
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS game_results (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    section TEXT NOT NULL,
                    difficulty TEXT NOT NULL,
                    score INTEGER NOT NULL,
                    total_questions INTEGER NOT NULL,
                    duration_seconds INTEGER NOT NULL,
                    played_at TEXT DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (user_id) REFERENCES users(id)
                )
            """);
        }
    }

    public boolean registerUser(String username, String passwordHash) {
        String sql = "INSERT INTO users (username, password_hash) VALUES (?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, username);
            stmt.setString(2, passwordHash);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    public String getPasswordHash(String username) {
        String sql = "SELECT password_hash FROM users WHERE username = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getString("password_hash");
            }
        } catch (SQLException e) {
            return null;
        }
        return null;
    }

    public Integer getUserId(String username) {
        String sql = "SELECT id FROM users WHERE username = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("id");
            }
        } catch (SQLException e) {
            return null;
        }
        return null;
    }

    public boolean saveGameResult(int userId, String section, String difficulty,
                                   int score, int totalQuestions, int durationSeconds) {
        String sql = "INSERT INTO game_results (user_id, section, difficulty, score, total_questions, duration_seconds) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            stmt.setString(2, section);
            stmt.setString(3, difficulty);
            stmt.setInt(4, score);
            stmt.setInt(5, totalQuestions);
            stmt.setInt(6, durationSeconds);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    public Map<String, Object> getUserStats(int userId) {
        Map<String, Object> stats = new HashMap<>();
        String sql = """
            SELECT
                COUNT(*) AS games_played,
                AVG(CAST(score AS REAL) / total_questions) * 100 AS avg_percentage,
                AVG(duration_seconds) AS avg_duration_seconds,
                (SELECT section FROM game_results WHERE user_id = ?
                 GROUP BY section ORDER BY COUNT(*) DESC LIMIT 1) AS most_common_section,
                (SELECT difficulty FROM game_results WHERE user_id = ?
                 GROUP BY difficulty ORDER BY COUNT(*) DESC LIMIT 1) AS most_common_difficulty
            FROM game_results WHERE user_id = ?
            """;
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            stmt.setInt(2, userId);
            stmt.setInt(3, userId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                stats.put("gamesPlayed", rs.getInt("games_played"));
                stats.put("averagePercentage", rs.getDouble("avg_percentage"));
                stats.put("averageDurationSeconds", rs.getDouble("avg_duration_seconds"));
                stats.put("mostCommonSection", rs.getString("most_common_section"));
                stats.put("mostCommonDifficulty", rs.getString("most_common_difficulty"));
            }
        } catch (SQLException e) {
            return null;
        }
        return stats;
    }
}
