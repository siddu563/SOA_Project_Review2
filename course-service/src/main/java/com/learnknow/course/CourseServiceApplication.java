package com.learnknow.course;

import com.learnknow.course.model.Course;
import com.learnknow.course.model.Module;
import com.learnknow.course.model.Resource;
import com.learnknow.course.repository.CourseRepository;
import com.learnknow.course.repository.ModuleRepository;
import com.learnknow.course.repository.ResourceRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

@SpringBootApplication
public class CourseServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseServiceApplication.class, args);
    }

    public record CourseRequest(
            @NotBlank(message = "Title must not be blank") String title,
            String description,
            String level
    ) {}

    public record ModuleRequest(
            @NotBlank(message = "Module title must not be blank") String title,
            Integer sequenceNo
    ) {}

    public record ResourceRequest(
            @NotBlank(message = "Resource title must not be blank") String title,
            String resourceType,
            String contentUrl,
            String accessLevel
    ) {}

    public record CourseStatsResponse(long totalCourses, long totalModules, long totalResources) {}

    @RestController
    @RequestMapping("/api/courses")
    public static class CourseController {
        private final CourseRepository courses;
        private final ModuleRepository modules;
        private final ResourceRepository resources;

        public CourseController(CourseRepository courses, ModuleRepository modules, ResourceRepository resources) {
            this.courses = courses;
            this.modules = modules;
            this.resources = resources;
        }

        @GetMapping
        @Transactional(readOnly = true)
        public List<Course> all(
                @RequestParam(value = "level", required = false) String level,
                @RequestParam(value = "q", required = false) String query) {
            if (level != null && !level.isBlank()) {
                return courses.findByLevelIgnoreCase(level.trim());
            }
            if (query != null && !query.isBlank()) {
                return courses.findByTitleContainingIgnoreCase(query.trim());
            }
            return courses.findAll();
        }

        @GetMapping("/stats")
        @Transactional(readOnly = true)
        public CourseStatsResponse stats() {
            return new CourseStatsResponse(courses.count(), modules.count(), resources.count());
        }

        @GetMapping("/{id}")
        @Transactional(readOnly = true)
        public Course one(@PathVariable("id") Long id) {
            return courses.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("Course not found with id: " + id));
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public Course create(@Valid @RequestBody CourseRequest r) {
            Course c = new Course();
            c.title = r.title().trim();
            c.description = r.description();
            c.level = (r.level() == null || r.level().isBlank()) ? "BEGINNER" : r.level().trim().toUpperCase();
            return courses.save(c);
        }

        @PutMapping("/{id}")
        @Transactional
        public Course update(@PathVariable("id") Long id, @Valid @RequestBody CourseRequest r) {
            Course c = one(id);
            c.title = r.title().trim();
            c.description = r.description();
            if (r.level() != null && !r.level().isBlank()) {
                c.level = r.level().trim().toUpperCase();
            }
            return courses.save(c);
        }

        @DeleteMapping("/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void delete(@PathVariable("id") Long id) {
            Course c = one(id);
            courses.delete(c);
        }

        @GetMapping("/{courseId}/modules")
        @Transactional(readOnly = true)
        public List<Module> getModules(@PathVariable("courseId") Long courseId) {
            one(courseId);
            return modules.findByCourseIdOrderBySequenceNo(courseId);
        }

        @PostMapping("/{courseId}/modules")
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public Module addModule(@PathVariable("courseId") Long courseId, @Valid @RequestBody ModuleRequest r) {
            Course course = one(courseId);
            Module m = new Module();
            m.course = course;
            m.courseId = course.id;
            m.title = r.title().trim();
            m.sequenceNo = r.sequenceNo() != null ? r.sequenceNo() : 1;
            return modules.save(m);
        }

        @PutMapping("/modules/{moduleId}")
        @Transactional
        public Module updateModule(@PathVariable("moduleId") Long moduleId, @Valid @RequestBody ModuleRequest r) {
            Module m = modules.findById(moduleId)
                    .orElseThrow(() -> new NoSuchElementException("Module not found with id: " + moduleId));
            m.title = r.title().trim();
            if (r.sequenceNo() != null) {
                m.sequenceNo = r.sequenceNo();
            }
            return modules.save(m);
        }

        @DeleteMapping("/modules/{moduleId}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void deleteModule(@PathVariable("moduleId") Long moduleId) {
            Module m = modules.findById(moduleId)
                    .orElseThrow(() -> new NoSuchElementException("Module not found with id: " + moduleId));
            modules.delete(m);
        }

        @GetMapping("/modules/{moduleId}/resources")
        @Transactional(readOnly = true)
        public List<Resource> getResources(@PathVariable("moduleId") Long moduleId) {
            if (!modules.existsById(moduleId)) {
                throw new NoSuchElementException("Module not found with id: " + moduleId);
            }
            return resources.findByModuleId(moduleId);
        }

        @PostMapping("/modules/{moduleId}/resources")
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public Resource addResource(@PathVariable("moduleId") Long moduleId, @Valid @RequestBody ResourceRequest r) {
            Module module = modules.findById(moduleId)
                    .orElseThrow(() -> new NoSuchElementException("Module not found with id: " + moduleId));
            Resource res = new Resource();
            res.module = module;
            res.moduleId = module.id;
            res.title = r.title().trim();
            res.resourceType = (r.resourceType() == null || r.resourceType().isBlank()) ? "VIDEO" : r.resourceType().trim().toUpperCase();
            res.contentUrl = r.contentUrl();
            res.accessLevel = (r.accessLevel() == null || r.accessLevel().isBlank()) ? "ENROLLED" : r.accessLevel().trim().toUpperCase();
            return resources.save(res);
        }

        @PutMapping("/resources/{resourceId}")
        @Transactional
        public Resource updateResource(@PathVariable("resourceId") Long resourceId, @Valid @RequestBody ResourceRequest r) {
            Resource res = resources.findById(resourceId)
                    .orElseThrow(() -> new NoSuchElementException("Resource not found with id: " + resourceId));
            res.title = r.title().trim();
            if (r.resourceType() != null && !r.resourceType().isBlank()) {
                res.resourceType = r.resourceType().trim().toUpperCase();
            }
            if (r.contentUrl() != null) {
                res.contentUrl = r.contentUrl();
            }
            if (r.accessLevel() != null && !r.accessLevel().isBlank()) {
                res.accessLevel = r.accessLevel().trim().toUpperCase();
            }
            return resources.save(res);
        }

        @DeleteMapping("/resources/{resourceId}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void deleteResource(@PathVariable("resourceId") Long resourceId) {
            Resource res = resources.findById(resourceId)
                    .orElseThrow(() -> new NoSuchElementException("Resource not found with id: " + resourceId));
            resources.delete(res);
        }
    }
}
