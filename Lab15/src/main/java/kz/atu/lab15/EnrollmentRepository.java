package kz.atu.lab15;

import com.mongodb.ExplainVerbosity;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Updates;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class EnrollmentRepository {
    private final MongoDatabase db;
    private final MongoCollection<Document> courses;
    private final MongoCollection<Document> enrollments;

    public EnrollmentRepository(MongoDatabase db) {
        this.db = db;
        this.courses = db.getCollection("courses");
        this.enrollments = db.getCollection("enrollments");
    }

    public void initIndexes() {
        enrollments.createIndex(
                Indexes.compoundIndex(
                        Indexes.ascending("studentId"),
                        Indexes.ascending("courseId"),
                        Indexes.ascending("semester")
                ),
                new IndexOptions().unique(true).name("uq_student_course_semester")
        );
    }

    public void createSearchIndex() {
        enrollments.createIndex(
                Indexes.compoundIndex(
                        Indexes.ascending("courseId"),
                        Indexes.ascending("semester"),
                        Indexes.ascending("status")
                ),
                new IndexOptions().name("idx_course_semester_status")
        );
    }

    public void dropSearchIndex() {
        enrollments.dropIndex("idx_course_semester_status");
    }

    public void seedCourse(int courseId, String title, int seats) {
        courses.replaceOne(
                Filters.eq("_id", courseId),
                new Document("_id", courseId).append("title", title).append("seats", seats),
                new ReplaceOptions().upsert(true)
        );
    }

    public String enrollStudent(int studentId, int courseId, int semester) {
        UpdateResult seatUpdate = courses.updateOne(
                Filters.and(Filters.eq("_id", courseId), Filters.gt("seats", 0)),
                Updates.inc("seats", -1)
        );
        if (seatUpdate.getModifiedCount() == 0) {
            return "NO_SEATS";
        }

        Document doc = new Document("studentId", studentId)
                .append("courseId", courseId)
                .append("semester", semester)
                .append("status", "active")
                .append("createdAt", Instant.now().toString());

        try {
            enrollments.insertOne(doc);
            return "ENROLLED";
        } catch (MongoWriteException ex) {
            courses.updateOne(Filters.eq("_id", courseId), Updates.inc("seats", 1));
            if (ex.getError().getCode() == 11000) {
                return "DUPLICATE_E11000";
            }
            throw ex;
        }
    }

    public List<Document> findByStudent(int studentId) {
        return enrollments.find(Filters.eq("studentId", studentId)).into(new ArrayList<>());
    }

    public boolean updateStatus(int studentId, int courseId, int semester, String status) {
        UpdateResult res = enrollments.updateOne(
                Filters.and(
                        Filters.eq("studentId", studentId),
                        Filters.eq("courseId", courseId),
                        Filters.eq("semester", semester)
                ),
                Updates.set("status", status)
        );
        return res.getModifiedCount() > 0;
    }

    public boolean deleteEnrollment(int studentId, int courseId, int semester) {
        DeleteResult res = enrollments.deleteOne(
                Filters.and(
                        Filters.eq("studentId", studentId),
                        Filters.eq("courseId", courseId),
                        Filters.eq("semester", semester)
                )
        );
        return res.getDeletedCount() > 0;
    }

    public List<Document> findActiveByCourseAndSemester(int courseId, int semester) {
        return enrollments.find(
                Filters.and(
                        Filters.eq("courseId", courseId),
                        Filters.eq("semester", semester),
                        Filters.eq("status", "active")
                )
        ).into(new ArrayList<>());
    }

    public Document explainFindActive(int courseId, int semester) {
        return enrollments.find(
                Filters.and(
                        Filters.eq("courseId", courseId),
                        Filters.eq("semester", semester),
                        Filters.eq("status", "active")
                )
        ).explain(ExplainVerbosity.EXECUTION_STATS);
    }

    public boolean ping() {
        try {
            db.runCommand(new Document("ping", 1));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public String safeEnrollWithErrorHandling(int studentId, int courseId, int semester) {
        try {
            return enrollStudent(studentId, courseId, semester);
        } catch (MongoWriteException ex) {
            int code = ex.getError() != null ? ex.getError().getCode() : -1;
            if (code == 11000) {
                return "DUPLICATE_E11000";
            }
            if (code == 13) {
                return "PERMISSION_DENIED_READ_ONLY";
            }
            return "WRITE_ERROR_" + code;
        } catch (Exception ex) {
            return "DB_UNAVAILABLE: " + ex.getClass().getSimpleName();
        }
    }
}