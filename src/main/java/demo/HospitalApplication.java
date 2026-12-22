package demo;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
@RequestMapping("/api")
public class HospitalApplication {
    private static final Map<String, List<String>> FIELDS = Map.of(
        "departments", List.of("name", "content"),
        "schedules", List.of("department_id", "doctor", "shift_on", "slot"),
        "appointments", List.of("schedule_id", "patient"),
        "registrations", List.of("appointment_id", "operator"),
        "visits", List.of("registration_id", "content"),
        "admissions", List.of("visit_id", "ward", "admitted_on")
    );
    private final JdbcTemplate db;
    public HospitalApplication(JdbcTemplate db) { this.db = db; }
    public static void main(String[] args) { SpringApplication.run(HospitalApplication.class, args); }

    @GetMapping("/{module}")
    List<Map<String, Object>> list(@PathVariable String module) {
        fields(module);
        return db.queryForList("SELECT * FROM " + module + " ORDER BY id DESC");
    }

    @PostMapping("/{module}")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void create(@PathVariable String module, @RequestBody Map<String, Object> input) {
        var columns = fields(module);
        var values = values(columns, input);

        String markers = String.join(",", Collections.nCopies(columns.size(), "?"));
        db.update("INSERT INTO " + module + " (" + String.join(",", columns) + ") VALUES (" + markers + ")", values.toArray());
    }

    @PutMapping("/{module}/{id}")
    void edit(@PathVariable String module, @PathVariable long id, @RequestBody Map<String, Object> input) {
        var columns = mutable(module);
        var args = values(columns, input);
        args.add(id);
        String assignments = String.join(",", columns.stream().map(c -> c + "=?").toList());
        changed(db.update("UPDATE " + module + " SET " + assignments + " WHERE id=?", args.toArray()), module, id);
    }

    @DeleteMapping("/{module}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String module, @PathVariable long id) {
        mutable(module);
        changed(db.update("DELETE FROM " + module + " WHERE id=?", id), module, id);
    }

    private List<String> fields(String module) {
        var columns = FIELDS.get(module);
        if (columns == null) throw error(HttpStatus.NOT_FOUND, "模块不存在");
        return columns;
    }

    private List<String> mutable(String module) {
        if (!List.of("departments", "schedules").contains(module)) throw error(HttpStatus.METHOD_NOT_ALLOWED, "业务记录保留历史");
        return fields(module);
    }

    private ArrayList<Object> values(List<String> columns, Map<String, Object> input) {
        var result = new ArrayList<Object>();
        for (String field : columns) {
            Object value = input.get(field);
            result.add(switch (field) {
                case "department_id", "schedule_id", "appointment_id", "registration_id", "visit_id" -> identifier(value);
                case "shift_on", "admitted_on" -> date(value);
                case "code" -> text(value, 40);
                case "name" -> text(value, 120);
                case "doctor", "patient", "operator", "slot" -> text(value, 80);
                case "title", "location" -> text(value, 150);
                default -> text(value, 1500);
            });
        }
        return result;
    }

    private long identifier(Object value) {
        try {
            long id = Long.parseLong(String.valueOf(value));
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {}
        throw error(HttpStatus.BAD_REQUEST, "请选择有效的关联资料");
    }

    private LocalDate date(Object value) {
        try {
            LocalDate day = LocalDate.parse(String.valueOf(value));
            if (day.getYear() >= 1000 && day.getYear() <= 9999) return day;
        } catch (DateTimeParseException ignored) {}
        throw error(HttpStatus.BAD_REQUEST, "日期无效");
    }

    private String text(Object value, int limit) {
        if (value instanceof String text && !text.isBlank() && text.strip().length() <= limit) return text.strip();
        throw error(HttpStatus.BAD_REQUEST, "文本长度应在 1 到 " + limit + " 字符之间");
    }

    private void changed(int count, String module, long id) {
        if (count != 0) return;
        if (db.queryForList("SELECT id FROM " + module + " WHERE id=?", id).isEmpty()) throw error(HttpStatus.NOT_FOUND, "记录不存在");
        throw error(HttpStatus.CONFLICT, "当前状态不允许此操作");
    }

    private ResponseStatusException error(HttpStatus status, String message) { return new ResponseStatusException(status, message); }
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> problem(ResponseStatusException failure) {
        return ResponseEntity.status(failure.getStatus()).body(Map.of("error", failure.getReason()));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict() { return Map.of("error", "编号重复、关联资料不存在，或当前记录仍被引用"); }
}
