import java.util.*;
import java.io.*;

/**
 * Class: SnakeGame
 * Main game class. Contains the game loop, BFS path finding, collision handling,
 * scoring, drawing, and logging.
 */
public class SnakeGame {

    // ==================== CONSTANTS ====================
    static final int WIDTH = 75;              // Grid width (x axis)
    static final int HEIGHT = 10;             // Grid height (y axis)
    static final int SNAKE_COUNT = 2;         // Number of snakes in the game
    static final long TIMEOUT_MS = 10_000;    // Timeout in milliseconds (10 seconds)
    static final int MAX_SPEED = 5;           // Maximum speed value (1 = fastest)
    static final long TICK_MS = 100;          // Duration of one tick in ms
    static int[][] scoreMap = new int[WIDTH][HEIGHT]; // Score value for each cell
    // ==================== LOG ====================
    static PrintWriter logWriter;             // Writer for log.txt

    /**
     * Method: log
     * Parameters:
     *   message - text to write to the log file
     * Returns: void
     *
     * What it does:
     *   Writes the given message to log.txt and flushes immediately so that
     *   the log is up to date even if the program crashes.
     */
    static void log(String message) {
        if (logWriter != null) {
            logWriter.println(message);
            logWriter.flush();
        }
    }

    // ==================== GLOBAL STATE ====================
    static int[] food = new int[2];           // Food coordinates {x, y}
    static int[][] occupancy = new int[WIDTH][HEIGHT]; // -1 = empty, >=0 = snake id
    static List<Snake> snakes = new ArrayList<>(); // All snakes (ArrayList stays)
    static Random rnd = new Random();         // Random generator
    static long startTime;                    // Time when the current round started
    static boolean gameOver = false;          // True when the game has ended

    // ==================== MAIN ====================
    /**
     * Method: main
     * Parameters:
     *   args - command line arguments (not used)
     * Returns: void
     *
     * What it does (step by step):
     *   1. Opens log.txt (deletes it first if it exists).
     *   2. Initializes the game (snakes, food, scores).
     *   3. Starts a daemon thread that listens for 'q' key to quit.
     *   4. Runs the main game loop:
     *        - checks timeout
     *        - for each alive snake, decides if it moves this tick and runs BFS
     *        - moves all snakes that should move
     *        - draws the grid
     *        - checks if all snakes are dead
     *   5. Prints final results and closes the log file.
     */
    public static void main(String[] args) {
        // Open the log file (delete first to start fresh)
        try {
            File logFile = new File("log.txt");
            if (logFile.exists()) {
                logFile.delete();
            }
            logWriter = new PrintWriter(new FileWriter("log.txt"));
        } catch (IOException e) {
            System.out.println("Could not open log.txt: " + e.getMessage());
        }

        log("=== GAME STARTED === " + new Date());

        initialize();

        // Daemon thread: quit when the user presses 'q' + Enter
        Thread quitThread = new Thread(() -> {
            try {
                while (!gameOver) {
                    if (System.in.available() > 0) {
                        int c = System.in.read();
                        if (c == 'q' || c == 'Q') {
                            gameOver = true;
                            log("User quit.");
                            logWriter.close();
                            System.exit(0);
                        }
                    }
                    Thread.sleep(100);
                }
            } catch (Exception ignored) {}
        });
        quitThread.setDaemon(true);
        quitThread.start();

        log("[STARTING] Game loop is starting...");

        // ========== MAIN GAME LOOP ==========
        while (!gameOver) {
            long elapsed = System.currentTimeMillis() - startTime;

            // Timeout check: nobody ate the food within 10 seconds
            if (elapsed >= TIMEOUT_MS) {
                gameOver = true;
                log("TIMEOUT! Nobody ate the food within 10 seconds. Game over.");
                System.out.println("TIMEOUT! Nobody ate the food within 10 seconds. Game over.");
                break;
            }

            // Ask each alive snake whether it moves this tick and compute its next move
            for (Snake s : snakes) {
                s.willMoveThisTick = false;
                if (!s.alive) {
                    continue;                  // dead snakes are skipped
                }
                if (s.waitCounter > 0) {
                    s.waitCounter--;           // still waiting for its turn
                    continue;
                }
                // This snake moves this tick; it will wait (speed - 1) ticks afterwards
                s.willMoveThisTick = true;
                s.waitCounter = s.speed - 1;

                int[] nextStep = bfsNextStep(s);
                if (nextStep != null) {
                	s.direction = nextStep;
                } else {
                    // BFS could not find a path -> snake dies
                    s.alive = false;
                    s.willMoveThisTick = false;
                    removeFromGrid(s);
                    log("[DEAD] Snake " + s.id + " died: BFS found no path to the food.");
                }
            }

            moveAll();
            draw(elapsed);

            // Check if all snakes are dead
            boolean allDead = true;
            for (Snake s : snakes) {
                if (s.alive) {
                    allDead = false;
                    break;
                }
            }
            if (allDead) {
                gameOver = true;
                log("ALL SNAKES ARE DEAD! Game over.");
                System.out.println("ALL SNAKES ARE DEAD! Game over.");
                break;
            }
			// Pause the game loop for TICK_MS milliseconds (100 ms).
			// This controls the game speed: without it, the loop would run
			// thousands of times per second and the snakes would move too fast
			// to follow visually, the screen would flicker, and the CPU would
			// be fully utilized.
            try { Thread.sleep(TICK_MS); } catch (InterruptedException ignored) {}
        }

        printResults();
        log("=== GAME ENDED === " + new Date());
        logWriter.close();
    }

    // ==================== INITIALIZATION ====================
    /**
     * Method: initialize
     * Parameters: none
     * Returns: void
     *
     * What it does (step by step):
     *   1. Fills the occupancy grid with -1 (empty).
     *   2. Creates SNAKE_COUNT snakes at random positions.
     *      - Each snake gets a random speed (1-5).
     *      - Each snake gets a random display character from {'#', '*', '-'}.
     *   3. Generates the first food.
     *   4. Updates the scoring map.
     *   5. Records the start time and logs the initial state.
     *
     * Local variables:
     *   characters - available display characters for snakes
     *   x, y       - random coordinates for placing a snake
     *   speed      - random speed for the new snake
     */
    static void initialize() {
        // Step 1: empty occupancy grid
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                occupancy[x][y] = -1;
            }
        }

        // Step 2: create the snakes
        char[] characters = {'#', '*', '-'};
        for (int i = 0; i < SNAKE_COUNT; i++) {
            int x, y;
            do {
                x = rnd.nextInt(WIDTH);
                y = rnd.nextInt(HEIGHT);
            } while (occupancy[x][y] != -1);          // find an empty cell

            int speed = rnd.nextInt(MAX_SPEED) + 1;   // 1..5
            Snake s = new Snake(i, x, y, speed);
            s.character = characters[rnd.nextInt(characters.length)];
            snakes.add(s);
            occupancy[x][y] = s.id;
        }

        // Step 3 and 4: first food and score map
        generateFood();
        updateScores();

        // Step 5: start time
        startTime = System.currentTimeMillis();

        // Log the initial state
        log("=== INITIAL STATE ===");
        log("Grid: " + WIDTH + "x" + HEIGHT);
        log("Food: (" + food[0] + "," + food[1] + ")");
        for (Snake s : snakes) {
            log("Snake " + s.id + " | head: (" + s.head()[0] + "," + s.head()[1]
                + ") | speed: " + s.speed + " | character: " + s.character);
        }
        log("=====================");
    }

    // ==================== FOOD GENERATION ====================
    /**
     * Method: generateFood
     * Parameters: none
     * Returns: void
     *
     * What it does (step by step):
     *   1. Picks a random (x, y) inside the grid.
     *   2. Repeats until an empty cell is found, or up to 30 tries.
     *   3. Stores the result in the global 'food' array.
     */
    static void generateFood() {
        for (int tries = 0; tries < 30; tries++) {
            int x = rnd.nextInt(WIDTH);
            int y = rnd.nextInt(HEIGHT);
            if (occupancy[x][y] == -1) {
                food[0] = x;
                food[1] = y;
                return;
            }
        }
    }

    // ==================== SCORE MAP ====================
    /**
     * Method: updateScores
     * Parameters: none
     * Returns: void
     *
     * What it does (step by step):
     *   1. For each cell in the grid:
     *        - if occupied by a snake -> score = 0
     *        - if it is the food cell -> score = 0
     *        - otherwise -> score = 100 * (maxDist - dist) / maxDist
     *          (closer to food = higher score, farther = lower)
     *
     */
    static void updateScores() {
        int maxDist = (WIDTH - 1) + (HEIGHT - 1);
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                if (occupancy[x][y] != -1) {
                    scoreMap[x][y] = 0;                       // occupied by a snake
                } else if (x == food[0] && y == food[1]) {
                    scoreMap[x][y] = 0;                       // the food cell itself
                } else {
                    int dist = Math.abs(x - food[0]) + Math.abs(y - food[1]);
                    scoreMap[x][y] = (int) Math.round(100.0 * (maxDist - dist) / maxDist);
                }
            }
        }
    }

    // ==================== BFS ====================
    /**
     * Method: bfsNextStep
     * Parameters:
     *   snake - the snake whose next move we want to compute
     * Returns:
     *   int[] - direction (dx, dy) for the next move, or null if no path exists
     *
     * What it does (step by step):
     *   1. Gets the snake's head. If it is already on the food, returns null.
     *   2. Runs BFS from the head until it reaches the food:
     *   3. If the food was not reached, returns null.
     *   4. Otherwise, walks backwards from the food to the head,
     *      keeping the cell just before the head ("previous").
     *   5. Returns the direction from the head to "previous".
     *
     * Local variables:
     *   bx, by     - head x, y (shorthand)
     *   previous   - cell just before the head in the final path
     */
    static int[] bfsNextStep(Snake snake) {
        // Step 1: head position
        int[] head = snake.head();
        int bx = head[0], by = head[1];
        int[] previous = null;

        if (bx == food[0] && by == food[1]) {
            log("[BFS] Snake " + snake.id + " | head (" + bx + "," + by + ") is already on the food -> null");
            return null;
        }

        // Step 2: BFS from the head (snakes are NOT obstacles)
        boolean[][] visited = new boolean[WIDTH][HEIGHT];
        int[][] parentX = new int[WIDTH][HEIGHT];   // "came from" x
        int[][] parentY = new int[WIDTH][HEIGHT];   // "came from" y
        int[] dxs = {1, -1, 0, 0};
        int[] dys = {0, 0, 1, -1};

        MyQueue queue = new MyQueue();
        queue.enqueue(new int[]{bx, by});
        visited[bx][by] = true;
        parentX[bx][by] = -1;
        parentY[bx][by] = -1;
        boolean found = false;

        while (!queue.isEmpty()) {
            int[] cur = queue.dequeue();
            if (cur[0] == food[0] && cur[1] == food[1]) {
                found = true;
                break;
            }
            for (int d = 0; d < 4; d++) {
                int nx = cur[0] + dxs[d];
                int ny = cur[1] + dys[d];
                if (nx < 0 || nx >= WIDTH || ny < 0 || ny >= HEIGHT) continue;
                if (visited[nx][ny]) continue;
                visited[nx][ny] = true;
                parentX[nx][ny] = cur[0];
                parentY[nx][ny] = cur[1];
                queue.enqueue(new int[]{nx, ny});
            }
        }

        // Step 3: no path
        if (!found) {
            log("[BFS] Snake " + snake.id + " | head (" + bx + "," + by + ") | food ("
                + food[0] + "," + food[1] + ") | NO PATH");
            return null;
        }

        // Step 4: walk backwards from the food until the cell just before the head
        int cx = food[0], cy = food[1];
        while (parentX[cx][cy] != bx || parentY[cx][cy] != by) {
            int tx = parentX[cx][cy];
            int ty = parentY[cx][cy];
            cx = tx;
            cy = ty;
        }
        previous = new int[]{cx, cy};

        // Direction from head to "previous" = the first step of the path
        int dirX = previous[0] - bx;
        int dirY = previous[1] - by;
        log("[BFS] Snake " + snake.id + " | head (" + bx + "," + by + ") | food ("
            + food[0] + "," + food[1] + ") | next step: (" + dirX + "," + dirY + ")");
        return new int[]{dirX, dirY};
    }

    // ==================== MOVEMENT ====================
    /**
     * Method: moveAll
     * Parameters: none
     * Returns: void
     *
     * What it does (step by step):
     *   1. Computes the new head position for each snake that will move.
     *   2. Detects collisions:
     *        - collision with another snake -> both die
     *        - two snakes target the same cell -> both die
     *   3. Marks dead snakes and removes them from the grid.
     *   4. Moves alive snakes:
     *        - adds the new head cell to body
     *        - if food was eaten: do NOT remove the tail (snake grows)
     *        - else: remove the tail (snake keeps the same length)
     *   5. If food was eaten, generates new food, updates scores, resets timer.
     *
     * Local variables:
     *   newHeads  - next head position for each snake (null if not moving)
     *   willDie   - boolean array marking snakes that will die this tick
     *   foodEaten - true if any snake ate the food this tick
     *   eaterSnake- reference to the snake that ate the food (or null)
     */
    static void moveAll() {
        // Step 1: compute new head positions
        int[][] newHeads = new int[snakes.size()][];

        boolean[] willDie = new boolean[snakes.size()];

        for (int i = 0; i < snakes.size(); i++) {
            Snake s = snakes.get(i);
            if (s.alive && s.willMoveThisTick) {
                int[] h = s.head();
                newHeads[i] = new int[]{h[0] + s.direction[0], h[1] + s.direction[1]};
            }
        }

        // Step 2a: other-snake collision check
        for (int i = 0; i < snakes.size(); i++) {
            if (newHeads[i] == null) continue;
            int owner = occupancy[newHeads[i][0]][newHeads[i][1]];
            // Own cells (including own tail) are allowed; only other snakes matter.
            // Snake ids are 0,1,2,... in list order, so owner id == list index.
            if (owner != -1 && owner != snakes.get(i).id) {
                willDie[i] = true;
                willDie[owner] = true;
                log("[COLLISION] Snake " + snakes.get(i).id + " hit Snake " + owner + " at ("
                    + newHeads[i][0] + "," + newHeads[i][1] + "). Both die.");
            }
        }

        // Step 2b: two snakes targeting the same cell -> both die
        for (int i = 0; i < snakes.size(); i++) {
            for (int j = i + 1; j < snakes.size(); j++) {
                if (newHeads[i] != null && newHeads[j] != null
                        && newHeads[i][0] == newHeads[j][0] && newHeads[i][1] == newHeads[j][1]) {
                    willDie[i] = true;
                    willDie[j] = true;
                    log("[COLLISION] Snakes " + snakes.get(i).id + " and " + snakes.get(j).id
                        + " targeted the same cell (" + newHeads[i][0] + "," + newHeads[i][1]
                        + "). Both die.");
                }
            }
        }

        // Step 3: remove dead snakes from the grid
        for (int i = 0; i < snakes.size(); i++) {
            if (willDie[i]) {
                Snake s = snakes.get(i);
                s.alive = false;
                s.willMoveThisTick = false;
                removeFromGrid(s);
                newHeads[i] = null;
                log("[DEAD] Snake " + s.id + " died and was removed from the grid.");
            }
        }
 
        // Step 4: move alive snakes
        boolean foodEaten = false;
        Snake eaterSnake = null;

        for (int i = 0; i < snakes.size(); i++) {
            Snake s = snakes.get(i);
            if (!s.alive || newHeads[i] == null) continue;

            int nx = newHeads[i][0];
            int ny = newHeads[i][1];

            // Gain the score of the cell it enters
            s.score += scoreMap[nx][ny];

            boolean ate = (nx == food[0] && ny == food[1]);
            s.body.addFirst(new int[]{nx, ny});

            if (ate) {
                // Snake grows: the tail is NOT removed. +2000 bonus.
                s.score += 2000;
                foodEaten = true;
                eaterSnake = s;
            } else {
                // Normal move: remove the tail
                int[] removed = s.body.removeLast();
                // Free the old tail cell only if no other body cell uses it
                // (this also keeps the cell when the head moves into its own tail)
                boolean stillInBody = false;
                for (int k = 0; k < s.body.size(); k++) {
                    int[] c = s.body.get(k);
                    if (c[0] == removed[0] && c[1] == removed[1]) {
                        stillInBody = true;
                        break;
                    }
                }
                if (!stillInBody && occupancy[removed[0]][removed[1]] == s.id) {
                    occupancy[removed[0]][removed[1]] = -1;
                }
            }
            occupancy[nx][ny] = s.id;
        }

        // Step 5: if food was eaten, spawn new food and reset the timer
        if (foodEaten) {
            log("[FOOD EATEN] Snake " + (eaterSnake != null ? eaterSnake.id : -1)
                + " ate the food. Score: " + (eaterSnake != null ? eaterSnake.score : -1));
            generateFood();
            updateScores();
            startTime = System.currentTimeMillis();
            log("[NEW FOOD] Food: (" + food[0] + "," + food[1] + ")");
        }
    }

    // ==================== REMOVE FROM GRID ====================
    /**
     * Method: removeFromGrid
     * Parameters:
     *   s - the snake whose cells should be cleared
     * Returns: void
     *
     * What it does:
     *   For every cell in the snake's body, sets occupancy to -1
     *   (as long as the cell still belongs to this snake).
     *
     */
    static void removeFromGrid(Snake s) {
        for (int i = 0; i < s.body.size(); i++) {
            int[] c = s.body.get(i);
            if (occupancy[c[0]][c[1]] == s.id) {
                occupancy[c[0]][c[1]] = -1;
            }
        }
    }

    // ==================== DRAW ====================
    /**
     * Method: draw
     * Parameters:
     *   elapsedMs - elapsed time since the current round started (ms)
     * Returns: void
     *
     * What it does (step by step):
     *   1. Clears the console (uses 'cls' on Windows, 'clear' elsewhere).
     *   2. Builds the header:
     *        - title, remaining time, food position, per-snake info
     *   3. Draws the bordered grid:
     *        - 'O' for food
     *        - snake's character for each snake cell
     *        - ' ' for empty cells
     *   4. Prints the buffer to the console.
     *   5. Writes per-tick debug info to log.txt.
     *
     * Local variables:
     *   remaining - remaining time until timeout (ms)
     *   sb        - StringBuilder used to build the output
     */
    static void draw(long elapsedMs) {
        // Step 1: clear the console
        try {
            if (System.getProperty("os.name").contains("Windows")) {
                new ProcessBuilder("cmd", "/c", "cls").inheritIO().start().waitFor();
            } else {
                new ProcessBuilder("clear").inheritIO().start().waitFor();
            }
        } catch (Exception e) {
            // silently ignore
        }

        StringBuilder sb = new StringBuilder();

        // Step 2: header
        long remaining = Math.max(0, TIMEOUT_MS - elapsedMs);
        sb.append("=== SNAKE GAME ===\n");
        sb.append("Time left: ").append(remaining / 1000.0).append(" s\n");
        sb.append("Food: (").append(food[0]).append(",").append(food[1]).append(")\n");
        for (Snake s : snakes) {
            sb.append("Snake ").append(s.id)
              .append(" [speed=").append(s.speed).append("]")
              .append(" score=").append(s.score)
              .append(s.alive ? " (alive)" : " (dead)").append("\n");
        }
        sb.append("(press q + Enter to quit)\n\n");

        // Step 3: top border
        sb.append("+");
        for (int i = 0; i < WIDTH; i++) sb.append("-");
        sb.append("+\n");

        // Step 3b: grid rows
        for (int y = 0; y < HEIGHT; y++) {
            sb.append("|");
            for (int x = 0; x < WIDTH; x++) {
                if (x == food[0] && y == food[1]) {
                    sb.append("O");
                } else if (occupancy[x][y] != -1) {
                    sb.append(snakes.get(occupancy[x][y]).character);
                } else {
                    sb.append(" ");
                }
            }
            sb.append("|\n");
        }

        // Step 3c: bottom border
        sb.append("+");
        for (int i = 0; i < WIDTH; i++) sb.append("-");
        sb.append("+\n");

        // Step 4: print to console
        System.out.print(sb);

        // Step 5: log per-tick debug info
        log("[TICK] Time: " + (elapsedMs / 1000.0) + " s");
        for (Snake s : snakes) {
            int[] h = s.head();
            log("  Snake " + s.id + " | head: (" + h[0] + "," + h[1] + ")"
                + " | dir: (" + s.direction[0] + "," + s.direction[1] + ")"
                + " | score: " + s.score
                + " | length: " + s.body.size()
                + " | moves this tick: " + s.willMoveThisTick
                + " | " + (s.alive ? "alive" : "DEAD"));
        }
    }

    // ==================== FINAL RESULTS ====================
    /**
     * Method: printResults
     * Parameters: none
     * Returns: void
     *
     * What it does:
     *   Writes the final state of each snake (id, speed, score, alive/dead)
     *   to the log file.
     */
    static void printResults() {
        log("=== GAME OVER ===");
        for (Snake s : snakes) {
            log("Snake " + s.id +
                " | speed=" + s.speed +
                " | score=" + s.score +
                " | " + (s.alive ? "alive" : "DEAD"));
        }
    }
}