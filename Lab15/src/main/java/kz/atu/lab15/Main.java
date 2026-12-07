package kz.atu.lab15;

import com.mongodb.client.MongoDatabase;
import org.bson.Document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        MongoDatabase db = MongoConfig.getDatabase();
        EnrollmentRepository repo = new EnrollmentRepository(db);

        repo.initIndexes();
        repo.seedCourse(501, "NoSQL Technologies", 30);

        // Заполняем 1200 записей (включая studentId 1001..1100) для бенчмарка
        List<Document> batch = new ArrayList<>();
        for (int i = 0; i < 1200; i++) {
            int studentId = 1001 + (i % 100);      // 100 студентов: 1001..1100
            int courseId = 501 + (i / 100);       // 12 курсов: 501..512 (по 100 студентов на каждый)
            batch.add(new Document("studentId", studentId)
                    .append("courseId", courseId)
                    .append("semester", 5)
                    .append("status", i % 3 == 0 ? "active" : "cancelled"));
        }
        db.getCollection("enrollments").deleteMany(new Document());
        repo.initIndexes();
        db.getCollection("enrollments").insertMany(batch);

        System.out.println("Тест 1 (успех): " + repo.enrollStudent(2001, 501, 5));
        System.out.println("Тест 2 (дубль E11000): " + repo.enrollStudent(2001, 501, 5));
        System.out.println("Тест 3 (обновление статуса): " + repo.updateStatus(2001, 501, 5, "cancelled"));
        System.out.println("Тест 4 (удаление): " + repo.deleteEnrollment(2001, 501, 5));

        System.out.println("\n--- БЕНЧМАРК ДО ИНДЕКСА ---");
        try { repo.dropSearchIndex(); } catch (Exception ignored) {}
        runBenchmark(repo);

        System.out.println("\n--- БЕНЧМАРК ПОСЛЕ ИНДЕКСА ---");
        repo.createSearchIndex();
        runBenchmark(repo);

        MongoConfig.close();
    }

    private static void runBenchmark(EnrollmentRepository repo) {
        // Прогрев
        for (int i = 0; i < 30; i++) {
            repo.findActiveByCourseAndSemester(501, 5);
        }

        for (int run = 1; run <= 3; run++) {
            List<Double> latMs = new ArrayList<>();
            int errors = 0;
            long startAll = System.nanoTime();

            for (int i = 0; i < 200; i++) {
                long t0 = System.nanoTime();
                try {
                    repo.findActiveByCourseAndSemester(501, 5);
                    latMs.add((System.nanoTime() - t0) / 1_000_000.0);
                } catch (Exception e) {
                    errors++;
                }
            }

            double elapsedSec = (System.nanoTime() - startAll) / 1_000_000_000.0;
            Collections.sort(latMs);
            double p50 = latMs.get((int) Math.ceil(0.50 * latMs.size()) - 1);
            double p95 = latMs.get((int) Math.ceil(0.95 * latMs.size()) - 1);
            double p99 = latMs.get((int) Math.ceil(0.99 * latMs.size()) - 1);
            double opsPerSec = latMs.size() / elapsedSec;

            System.out.printf("Повтор %d: P50=%.3f ms | P95=%.3f ms | P99=%.3f ms | ops/s=%.1f | errors=%d%n",
                    run, p50, p95, p99, opsPerSec, errors);
        }
    }
}