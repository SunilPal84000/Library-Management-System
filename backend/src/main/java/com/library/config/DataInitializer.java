package com.library.config;

import com.library.entity.*;
import com.library.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final LibrarianRepository librarianRepository;
    private final StudentRepository studentRepository;
    private final CategoryRepository categoryRepository;
    private final BookRepository bookRepository;
    private final LibrarySettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin-seed.email:admin@library.edu}")
    private String adminEmail;
    @Value("${app.admin-seed.password:Admin@Library2026!}")
    private String adminPassword;
    @Value("${app.admin-seed.name:Chief Administrator}")
    private String adminName;

    @Value("${app.librarian-seed.email:librarian@library.edu}")
    private String librarianEmail;
    @Value("${app.librarian-seed.password:Librarian@2026!}")
    private String librarianPassword;
    @Value("${app.librarian-seed.name:Head Librarian}")
    private String librarianName;

    @Value("${app.student-seed.email:student@library.edu}")
    private String studentEmail;
    @Value("${app.student-seed.password:Student@2026!}")
    private String studentPassword;

    public DataInitializer(RoleRepository roleRepository, UserRepository userRepository,
                           LibrarianRepository librarianRepository, StudentRepository studentRepository,
                           CategoryRepository categoryRepository, BookRepository bookRepository,
                           LibrarySettingRepository settingRepository, PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.librarianRepository = librarianRepository;
        this.studentRepository = studentRepository;
        this.categoryRepository = categoryRepository;
        this.bookRepository = bookRepository;
        this.settingRepository = settingRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedRoles();
        seedSettings();
        seedCategoriesAndBooks();
        seedAdminUser();
        seedLibrarianUser();
        seedStudentUser();
    }

    private void seedRoles() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() ->
                    roleRepository.save(new Role(roleName)));
        }
    }

    private void seedSettings() {
        if (settingRepository.count() == 0) {
            settingRepository.save(new LibrarySetting("FINE_PER_DAY", "10.00", "Fine in INR per overdue day"));
            settingRepository.save(new LibrarySetting("DEFAULT_ISSUE_DAYS", "14", "Standard loan duration"));
            settingRepository.save(new LibrarySetting("MAX_BOOKS_STUDENT", "4", "Maximum concurrently issued books per student"));
            settingRepository.save(new LibrarySetting("LIBRARY_NAME", "LibraNova", "Official library title"));
            log.info("Initialized default library settings.");
        }
    }

    private void seedCategoriesAndBooks() {
        if (categoryRepository.count() == 0) {
            Category cs = new Category();
            cs.setName("Computer Science & Engineering");
            cs.setDescription("Software Engineering, Cloud, Algorithms, and Artificial Intelligence");
            cs = categoryRepository.save(cs);

            Category math = new Category();
            math.setName("Mathematics & Statistics");
            math.setDescription("Calculus, Linear Algebra, Discrete Mathematics, and Optimization");
            math = categoryRepository.save(math);

            Category bus = new Category();
            bus.setName("Business & Management");
            bus.setDescription("Operations, Finance, Strategic Leadership, and Economics");
            bus = categoryRepository.save(bus);

            // Seed initial books
            Book b1 = new Book();
            b1.setIsbn("978-0134685991");
            b1.setTitle("Effective Java (3rd Edition)");
            b1.setAuthor("Joshua Bloch");
            b1.setPublisher("Addison-Wesley");
            b1.setPublicationYear(2018);
            b1.setCategory(cs);
            b1.setQuantity(5);
            b1.setAvailableQuantity(5);
            b1.setShelfLocation("CS-01-A");
            b1.setDescription("The definitive guide to Java platform best practices.");
            bookRepository.save(b1);

            Book b2 = new Book();
            b2.setIsbn("978-0262033848");
            b2.setTitle("Introduction to Algorithms (CLRS)");
            b2.setAuthor("Thomas H. Cormen, Charles E. Leiserson");
            b2.setPublisher("MIT Press");
            b2.setPublicationYear(2022);
            b2.setCategory(cs);
            b2.setQuantity(4);
            b2.setAvailableQuantity(4);
            b2.setShelfLocation("CS-02-B");
            b2.setDescription("Comprehensive algorithmic foundations.");
            bookRepository.save(b2);

            Book b3 = new Book();
            b3.setIsbn("978-0321125217");
            b3.setTitle("Domain-Driven Design: Tackling Complexity in the Heart of Software");
            b3.setAuthor("Eric Evans");
            b3.setPublisher("Addison-Wesley");
            b3.setPublicationYear(2003);
            b3.setCategory(cs);
            b3.setQuantity(3);
            b3.setAvailableQuantity(3);
            b3.setShelfLocation("CS-03-C");
            b3.setDescription("Foundations of modern software architecture.");
            bookRepository.save(b3);

            log.info("Initialized categories and demonstration book inventory.");
        }
    }

    private void seedAdminUser() {
        if (adminEmail != null && !adminEmail.isBlank()
                && adminPassword != null && !adminPassword.isBlank()
                && !userRepository.existsByEmailIgnoreCase(adminEmail)) {
            Role adminRole = roleRepository.findByName(RoleName.ROLE_ADMIN).orElseThrow();
            User user = new User();
            user.setEmail(adminEmail.toLowerCase().trim());
            user.setPasswordHash(passwordEncoder.encode(adminPassword));
            user.setFirstName("Chief");
            user.setLastName("Administrator");
            user.setActive(true);
            user.setRoles(Set.of(adminRole));
            userRepository.save(user);
            log.info("Initialized default Administrator: {}", adminEmail);
        }
    }

    private void seedLibrarianUser() {
        if (librarianEmail != null && !librarianEmail.isBlank()
                && librarianPassword != null && !librarianPassword.isBlank()
                && !userRepository.existsByEmailIgnoreCase(librarianEmail)) {
            Role libRole = roleRepository.findByName(RoleName.ROLE_LIBRARIAN).orElseThrow();
            User user = new User();
            user.setEmail(librarianEmail.toLowerCase().trim());
            user.setPasswordHash(passwordEncoder.encode(librarianPassword));
            user.setFirstName("Head");
            user.setLastName("Librarian");
            user.setPhone("+91 9876543210");
            user.setActive(true);
            user.setRoles(Set.of(libRole));
            user = userRepository.save(user);

            Librarian librarian = new Librarian();
            librarian.setUser(user);
            librarian.setEmployeeCode("LIB-0001");
            librarian.setPhone("+91 9876543210");
            librarian.setDesignation("Head of Acquisitions");
            librarianRepository.save(librarian);
            log.info("Initialized default Librarian: {}", librarianEmail);
        }
    }

    private void seedStudentUser() {
        if (studentEmail != null && !studentEmail.isBlank()
                && studentPassword != null && !studentPassword.isBlank()
                && !userRepository.existsByEmailIgnoreCase(studentEmail)) {
            Role studentRole = roleRepository.findByName(RoleName.ROLE_STUDENT).orElseThrow();
            User user = new User();
            user.setEmail(studentEmail.toLowerCase().trim());
            user.setPasswordHash(passwordEncoder.encode(studentPassword));
            user.setFirstName("Aarav");
            user.setLastName("Verma");
            user.setPhone("+91 9811223344");
            user.setActive(true);
            user.setRoles(Set.of(studentRole));
            user = userRepository.save(user);

            Student student = new Student();
            student.setUser(user);
            student.setStudentCode("STU20260001");
            student.setPhone("+91 9811223344");
            student.setDepartment("Computer Science");
            student.setSemester("4th Semester");
            student.setAddress("Campus Hostel Block A, Room 108");
            student.setMembershipStatus(MembershipStatus.ACTIVE);
            studentRepository.save(student);
            log.info("Initialized sample Student: {}", studentEmail);
        }
    }
}
