import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Arrays;
import jukebox.persistence.SqliteSongRequestRepository;
import jukebox.queue.FairRotation;
import jukebox.queue.QueueService;

/** Run with JDK 17: java -cp <release.jar> tools/QueueBenchmark.java <output.csv> */
class QueueBenchmark {
    private static final int WARMUP = 100;
    private static final int SAMPLES = 200;
    private static volatile int consumed;

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Pass an output CSV path");
        var output = Path.of(args[0]);
        var lines = new java.util.ArrayList<String>();
        lines.add("pending,phase,sample,nanoseconds");
        System.out.println("java=" + System.getProperty("java.version") + ", os=" + System.getProperty("os.name")
                + ", arch=" + System.getProperty("os.arch") + ", cpus=" + Runtime.getRuntime().availableProcessors());
        System.out.println("warmup=" + WARMUP + ", samples=" + SAMPLES + ", players=50, round=active");
        for (int count : new int[] {100, 1000, 5000}) {
            var directory = Files.createTempDirectory("jukebox-benchmark-");
            try {
                var db = directory.resolve("queue.db");
                var repository = new SqliteSongRequestRepository(db, java.time.Clock.systemUTC());
                seed(db, count + 1);
                var service = new QueueService(repository.getQueueStore());
                service.next();
                var snapshot = repository.getQueueStore().readQueue();
                var expected = service.list().getUpcoming().stream().map(r -> r.getId()).toList();
                var ordered = String.join("\n", expected).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                var digest = java.util.HexFormat.of().formatHex(
                        java.security.MessageDigest.getInstance("SHA-256").digest(ordered));
                System.out.println("pending=" + count + ", order_sha256=" + digest);
                if (expected.size() != count) throw new AssertionError("Wrong queue size");
                // Compare the complete order, not just the count, between consecutive read-only calls.
                if (!expected.equals(service.list().getUpcoming().stream().map(r -> r.getId()).toList())) {
                    throw new AssertionError("Unstable queue order");
                }
                measure(lines, count, "store", () -> repository.getQueueStore().readQueue().getPending().size());
                measure(lines, count, "ordering", () -> FairRotation.INSTANCE
                        .orderFromRound(snapshot.getPending(), snapshot.getRound()).size());
                measure(lines, count, "query", () -> service.list().getUpcoming().size());
            } finally {
                // The directory is created above exclusively for this run; no caller-supplied path is deleted.
                try (var paths = Files.walk(directory)) {
                    for (var path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
        }
        Files.write(output, lines);
        System.out.println("consumed=" + consumed + ", raw_samples=" + output.toAbsolutePath());
    }

    private static void measure(java.util.List<String> lines, int count, String phase,
                                java.util.function.IntSupplier operation) {
        for (int i = 0; i < WARMUP; i++) consumed = operation.getAsInt();
        var times = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            long start = System.nanoTime();
            int result = operation.getAsInt();
            times[i] = System.nanoTime() - start;
            consumed = result;
            if (result != count) throw new AssertionError("Wrong result size");
        }
        for (int i = 0; i < SAMPLES; i++) {
            lines.add(count + "," + phase + "," + i + "," + times[i]);
        }
        Arrays.sort(times);
        System.out.printf(java.util.Locale.ROOT, "%d %s median=%.3f ms p95=%.3f ms%n",
                count, phase, times[SAMPLES / 2] / 1e6, times[(SAMPLES * 95 / 100) - 1] / 1e6);
    }

    private static void seed(Path db, int count) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath())) {
            connection.setAutoCommit(false);
            try (var statement = connection.prepareStatement("""
                    INSERT INTO song_requests(id,nickname,song_title,status,request_order,played_order,created_at)
                    VALUES(?,?,?,'PENDING',?,NULL,'2026-12-13T00:00:00Z')
                    """)) {
                for (int i = 1; i <= count; i++) {
                    statement.setString(1, "req-" + i);
                    statement.setString(2, "Player" + ((i * 17) % 50));
                    statement.setString(3, "Song " + i);
                    statement.setInt(4, i);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            try (var statement = connection.prepareStatement("UPDATE playback_metadata SET next_request_order=? WHERE id=1")) {
                statement.setInt(1, count + 1);
                statement.executeUpdate();
            }
            connection.commit();
        }
    }
}
