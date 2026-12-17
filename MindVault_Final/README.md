# MindVault — Java 21 CLI Project

MindVault is a command-line personal knowledge manager built with Java 21, Maven, JDBC and MySQL.

## Core features
1. Notes with flexible tags (no category field).
2. Search notes by title, content or tag.
3. Pin important notes.
4. Link related notes.
5. Attach images, PDFs and other files to notes. The app copies the file into the local `attachments` folder and stores its path in MySQL.
6. Flashcards connected to notes, with a simple study mode and review scheduling.
7. Task management: add tasks, optionally set a due date, view pending/completed tasks, and mark tasks complete.

## Requirements
- JDK 21
- Maven
- MySQL Server

## Setup
1. Open MySQL Workbench and run `database/schema.sql`.
2. Edit `src/main/resources/db.properties` and enter your MySQL password.
3. Open a terminal in the folder containing `pom.xml`.
4. Run:

   ```bash
   mvn clean compile
   mvn exec:java
   ```

## Important notes
- The project uses a separate database named `mindvault_final` so it does not overwrite an older `mindvault` database.
- File attachments are copied into the `attachments` folder inside the project directory. Keep this folder when moving or backing up the project.
- This is a local CLI app. It does not send operating-system push notifications.
- Use only files you have permission to store.

## Viva overview
- `Main.java` contains the menu and feature methods.
- `Database.java` loads connection settings and creates the JDBC connection.
- `PreparedStatement` safely passes user input to SQL.
- `note_tags` implements the many-to-many relationship between notes and tags.
- `attachments` stores file metadata and the copied file path; the actual file bytes remain on the computer.
- `flashcards` stores questions and answers linked to notes.
- `tasks` stores task titles, optional due dates and completion status.
