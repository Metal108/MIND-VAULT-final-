import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.*;
import java.util.Scanner;
import java.util.UUID;

public class Main {
    static Scanner input = new Scanner(System.in);

    public static void main(String[] args) {
        try (Connection connection = Database.connect()) {
            System.out.println("\n========== MINDVAULT ==========");
            System.out.println("Your personal knowledge manager");

            while (true) {
                System.out.println("""

                        1. Create a note
                        2. View all notes
                        3. Search notes
                        4. Pin / unpin a note
                        5. Link two notes
                        6. Attach an image or file
                        7. Create a flashcard
                        8. Study flashcards
                        9. Add a task
                        10. View tasks
                        11. Complete a task
                        0. Exit
                        """);
                System.out.print("Choose: ");
                String choice = input.nextLine().trim();

                try {
                    switch (choice) {
                        case "1" -> createNote(connection);
                        case "2" -> showNotes(connection, "");
                        case "3" -> searchNotes(connection);
                        case "4" -> togglePin(connection);
                        case "5" -> linkNotes(connection);
                        case "6" -> attachFile(connection);
                        case "7" -> createFlashcard(connection);
                        case "8" -> studyFlashcards(connection);
                        case "9" -> addTask(connection);
                        case "10" -> showTasks(connection);
                        case "11" -> completeTask(connection);
                        case "0" -> {
                            System.out.println("Goodbye. Keep learning!");
                            return;
                        }
                        default -> System.out.println("Invalid choice.");
                    }
                } catch (Exception e) {
                    System.out.println("Could not complete that action: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.out.println("Database connection failed: " + e.getMessage());
            System.out.println("Check MySQL, db.properties and database/schema.sql.");
        }
    }

    static void createNote(Connection c) throws Exception {
        System.out.print("Title: ");
        String title = input.nextLine();
        System.out.print("Content: ");
        String content = input.nextLine();
        System.out.print("Tags (comma separated, or blank): ");
        String[] tags = input.nextLine().split(",");

        String sql = "INSERT INTO notes(title, content) VALUES(?, ?)";
        int noteId;

        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, content);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                noteId = keys.getInt(1);
            }
        }

        for (String tag : tags) {
            tag = tag.trim().toLowerCase();
            if (tag.isEmpty()) continue;

            int tagId;
            String addTag = "INSERT INTO tags(name) VALUES(?) " +
                    "ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)";
            try (PreparedStatement ps = c.prepareStatement(addTag, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, tag);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    tagId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT IGNORE INTO note_tags(note_id, tag_id) VALUES(?, ?)")) {
                ps.setInt(1, noteId);
                ps.setInt(2, tagId);
                ps.executeUpdate();
            }
        }
        System.out.println("Note saved. ID: " + noteId);
    }

    static void showNotes(Connection c, String filter) throws Exception {
        String sql = """
                SELECT n.id, n.title, n.pinned,
                       GROUP_CONCAT(t.name ORDER BY t.name SEPARATOR ', ') AS tags
                FROM notes n
                LEFT JOIN note_tags nt ON n.id = nt.note_id
                LEFT JOIN tags t ON t.id = nt.tag_id
                WHERE n.title LIKE ? OR n.content LIKE ? OR t.name LIKE ?
                GROUP BY n.id
                ORDER BY n.pinned DESC, n.id DESC
                """;

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            String search = "%" + filter + "%";
            ps.setString(1, search);
            ps.setString(2, search);
            ps.setString(3, search);

            try (ResultSet rs = ps.executeQuery()) {
                System.out.println("\n--- YOUR NOTES ---");
                while (rs.next()) {
                    System.out.printf("#%d | %s%s | Tags: %s%n",
                            rs.getInt("id"),
                            rs.getBoolean("pinned") ? "[PINNED] " : "",
                            rs.getString("title"),
                            rs.getString("tags") == null ? "-" : rs.getString("tags"));
                }
            }
        }
    }

    static void searchNotes(Connection c) throws Exception {
        System.out.print("Search title, content or tag: ");
        showNotes(c, input.nextLine());
    }

    static void togglePin(Connection c) throws Exception {
        System.out.print("Note ID: ");
        int id = Integer.parseInt(input.nextLine());
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE notes SET pinned = NOT pinned WHERE id = ?")) {
            ps.setInt(1, id);
            System.out.println(ps.executeUpdate() == 1 ? "Pin status changed." : "Note not found.");
        }
    }

    static void linkNotes(Connection c) throws Exception {
        System.out.print("First note ID: ");
        int first = Integer.parseInt(input.nextLine());
        System.out.print("Second note ID: ");
        int second = Integer.parseInt(input.nextLine());

        if (first == second) {
            System.out.println("A note cannot link to itself.");
            return;
        }

        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO note_links(note_id, linked_note_id) VALUES(?, ?)")) {
            ps.setInt(1, first);
            ps.setInt(2, second);
            System.out.println(ps.executeUpdate() == 1 ? "Notes linked." : "Link already exists.");
        }
    }

    static void attachFile(Connection c) throws Exception {
        System.out.print("Note ID: ");
        int noteId = Integer.parseInt(input.nextLine());
        System.out.print("Full file path: ");
        Path source = Path.of(input.nextLine().replace("\"", ""));

        if (!Files.isRegularFile(source)) {
            System.out.println("File does not exist.");
            return;
        }

        Path folder = Path.of("attachments");
        Files.createDirectories(folder);
        String storedName = UUID.randomUUID() + "_" + source.getFileName();
        Path destination = folder.resolve(storedName);
        Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);

        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO attachments(note_id, original_name, stored_path) VALUES(?, ?, ?)")) {
            ps.setInt(1, noteId);
            ps.setString(2, source.getFileName().toString());
            ps.setString(3, destination.toString());
            ps.executeUpdate();
            System.out.println("File attached and copied to: " + destination);
        }
    }

    static void createFlashcard(Connection c) throws Exception {
        System.out.print("Related note ID: ");
        int noteId = Integer.parseInt(input.nextLine());
        System.out.print("Question: ");
        String question = input.nextLine();
        System.out.print("Answer: ");
        String answer = input.nextLine();

        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO flashcards(note_id, question, answer) VALUES(?, ?, ?)")) {
            ps.setInt(1, noteId);
            ps.setString(2, question);
            ps.setString(3, answer);
            ps.executeUpdate();
            System.out.println("Flashcard created.");
        }
    }

    static void studyFlashcards(Connection c) throws Exception {
        String sql = "SELECT id, question, answer FROM flashcards " +
                "WHERE next_review <= CURRENT_DATE ORDER BY next_review, id";

        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            boolean found = false;
            while (rs.next()) {
                found = true;
                int id = rs.getInt("id");
                System.out.println("\nQuestion: " + rs.getString("question"));
                System.out.print("Press Enter to reveal the answer...");
                input.nextLine();
                System.out.println("Answer: " + rs.getString("answer"));
                System.out.print("Did you remember it? (y = yes, n = practise again): ");
                boolean remembered = input.nextLine().trim().equalsIgnoreCase("y");

                String update = remembered
                        ? "UPDATE flashcards SET review_count = review_count + 1, " +
                          "next_review = DATE_ADD(CURRENT_DATE, INTERVAL 3 DAY) WHERE id = ?"
                        : "UPDATE flashcards SET next_review = CURRENT_DATE WHERE id = ?";

                try (PreparedStatement ps = c.prepareStatement(update)) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
            }
            if (!found) System.out.println("No flashcards are due. Create one from a note first.");
        }
    }


    static void addTask(Connection c) throws Exception {
        System.out.print("Task title: ");
        String title = input.nextLine();
        System.out.print("Due date (YYYY-MM-DD, or blank): ");
        String date = input.nextLine().trim();

        String sql = "INSERT INTO tasks(title, due_date) VALUES(?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, title);
            if (date.isEmpty()) {
                ps.setNull(2, Types.DATE);
            } else {
                ps.setDate(2, Date.valueOf(date));
            }
            ps.executeUpdate();
            System.out.println("Task added.");
        }
    }

    static void showTasks(Connection c) throws Exception {
        String sql = "SELECT id, title, due_date, status FROM tasks ORDER BY " +
                "CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END, due_date, id";

        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\\n--- YOUR TASKS ---");
            boolean found = false;
            while (rs.next()) {
                found = true;
                Date due = rs.getDate("due_date");
                System.out.printf("#%d | %s | Due: %s | %s%n",
                        rs.getInt("id"), rs.getString("title"),
                        due == null ? "Not set" : due.toString(),
                        rs.getString("status"));
            }
            if (!found) System.out.println("No tasks yet.");
        }
    }

    static void completeTask(Connection c) throws Exception {
        System.out.print("Task ID to mark complete: ");
        int id = Integer.parseInt(input.nextLine());

        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE tasks SET status = 'COMPLETED' WHERE id = ? AND status = 'PENDING'")) {
            ps.setInt(1, id);
            System.out.println(ps.executeUpdate() == 1
                    ? "Task marked as completed."
                    : "Pending task not found.");
        }
    }

}
