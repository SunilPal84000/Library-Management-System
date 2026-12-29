package com.library.service;

import com.library.dto.UserDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final StudentRepository studentRepository;
    private final LibrarianRepository librarianRepository;
    private final BookIssueRepository bookIssueRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       StudentRepository studentRepository, LibrarianRepository librarianRepository,
                       BookIssueRepository bookIssueRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.studentRepository = studentRepository;
        this.librarianRepository = librarianRepository;
        this.bookIssueRepository = bookIssueRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ─── Students ────────────────────────────────────────────────────

    public List<UserDtos.StudentResponse> getAllStudents(String query) {
        return studentRepository.searchStudents(query).stream().map(this::toStudentResponse).toList();
    }

    public UserDtos.StudentResponse getStudentById(Long id) {
        return studentRepository.findById(id)
                .map(this::toStudentResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + id));
    }

    public UserDtos.StudentResponse getStudentByUserId(Long userId) {
        return studentRepository.findByUserId(userId)
                .map(this::toStudentResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
    }

    public UserDtos.StudentResponse getStudentByEmail(String email) {
        return studentRepository.findByUserEmailIgnoreCase(email)
                .map(this::toStudentResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with email: " + email));
    }

    @Transactional
    public UserDtos.StudentResponse createStudent(UserDtos.StudentCreateRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("An account with email '" + email + "' already exists.");
        }

        Role studentRole = roleRepository.findByName(RoleName.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_STUDENT)));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setPhone(req.phone() != null && !req.phone().isBlank() ? req.phone().trim() : null);
        user.setActive(true);
        user.setRoles(Set.of(studentRole));
        user = userRepository.save(user);

        Student student = new Student();
        student.setUser(user);
        student.setStudentCode(generateUniqueStudentCode());
        student.setPhone(req.phone());
        student.setDepartment(req.department());
        student.setSemester(req.semester());
        student.setAddress(req.address());
        student.setMembershipStatus(MembershipStatus.ACTIVE);

        return toStudentResponse(studentRepository.save(student));
    }

    @Transactional
    public UserDtos.StudentResponse updateStudent(Long id, UserDtos.StudentUpdateRequest req) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + id));

        User user = student.getUser();
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setPhone(req.phone() != null && !req.phone().isBlank() ? req.phone().trim() : null);
        if (req.active() != null) {
            user.setActive(req.active());
        }
        userRepository.save(user);

        student.setPhone(req.phone());
        student.setDepartment(req.department());
        student.setSemester(req.semester());
        student.setAddress(req.address());
        if (req.membershipStatus() != null) {
            student.setMembershipStatus(req.membershipStatus());
        }

        return toStudentResponse(studentRepository.save(student));
    }

    // ─── Librarians ──────────────────────────────────────────────────

    public List<UserDtos.LibrarianResponse> getAllLibrarians() {
        return librarianRepository.findAll().stream().map(this::toLibrarianResponse).toList();
    }

    public UserDtos.LibrarianResponse getLibrarianById(Long id) {
        return librarianRepository.findById(id)
                .map(this::toLibrarianResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Librarian not found with id: " + id));
    }

    @Transactional
    public UserDtos.LibrarianResponse createLibrarian(UserDtos.LibrarianCreateRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("An account with email '" + email + "' already exists.");
        }

        Role librarianRole = roleRepository.findByName(RoleName.ROLE_LIBRARIAN)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_LIBRARIAN)));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setPhone(req.phone() != null && !req.phone().isBlank() ? req.phone().trim() : null);
        user.setActive(true);
        user.setRoles(Set.of(librarianRole));
        user = userRepository.save(user);

        Librarian librarian = new Librarian();
        librarian.setUser(user);
        librarian.setEmployeeCode(generateUniqueEmployeeCode());
        librarian.setPhone(req.phone());
        librarian.setDesignation(req.designation() != null ? req.designation() : "Assistant Librarian");

        return toLibrarianResponse(librarianRepository.save(librarian));
    }

    @Transactional
    public void toggleUserActive(Long userId, boolean active) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        user.setActive(active);
        if (!active) {
            user.incrementTokenVersion();
        }
        userRepository.save(user);
    }

    @Transactional
    public void deleteStudent(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + studentId));
        long activeLoans = bookIssueRepository.countByStudentIdAndStatusIn(
                studentId, Set.of(IssueStatus.ISSUED, IssueStatus.OVERDUE));
        if (activeLoans > 0) {
            throw new BadRequestException("Cannot deactivate student while " + activeLoans + " active book loan(s) remain unreturned.");
        }
        student.setMembershipStatus(MembershipStatus.SUSPENDED);
        studentRepository.save(student);
        User user = student.getUser();
        user.setActive(false);
        user.incrementTokenVersion();
        userRepository.save(user);
    }

    public List<UserDtos.UserSummaryResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toUserSummaryResponse).toList();
    }

    public List<UserDtos.RoleResponse> getAllRoles() {
        return roleRepository.findAll().stream()
                .map(r -> new UserDtos.RoleResponse(r.getId(), r.getName().name()))
                .toList();
    }

    @Transactional
    public UserDtos.UserSummaryResponse updateUserRoles(Long userId, Set<String> roleNames) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        Set<Role> newRoles = new HashSet<>();
        for (String name : roleNames) {
            RoleName enumName;
            try {
                enumName = RoleName.valueOf(name.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Invalid role name: " + name);
            }
            Role role = roleRepository.findByName(enumName)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + name));
            newRoles.add(role);
        }
        user.setRoles(newRoles);
        return toUserSummaryResponse(userRepository.save(user));
    }

    public UserDtos.UserSummaryResponse toUserSummaryResponse(User u) {
        Set<String> roles = u.getRoles().stream().map(r -> r.getName().name()).collect(Collectors.toSet());
        return new UserDtos.UserSummaryResponse(
                u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(),
                u.getFullName(), u.isActive(), roles, u.getCreatedAt()
        );
    }

    private String generateUniqueStudentCode() {
        String code;
        do {
            code = "STU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (studentRepository.existsByStudentCode(code));
        return code;
    }

    private String generateUniqueEmployeeCode() {
        String code;
        do {
            code = "LIB-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        } while (librarianRepository.existsByEmployeeCode(code));
        return code;
    }

    public UserDtos.StudentResponse toStudentResponse(Student s) {
        return new UserDtos.StudentResponse(
                s.getId(), s.getUser().getId(), s.getStudentCode(),
                s.getUser().getFirstName(), s.getUser().getLastName(), s.getUser().getFullName(),
                s.getUser().getEmail(), s.getPhone(), s.getDepartment(), s.getSemester(),
                s.getAddress(), s.getMembershipStatus(), s.getUser().isActive(), s.getCreatedAt()
        );
    }

    public UserDtos.LibrarianResponse toLibrarianResponse(Librarian l) {
        return new UserDtos.LibrarianResponse(
                l.getId(), l.getUser().getId(), l.getEmployeeCode(),
                l.getUser().getFirstName(), l.getUser().getLastName(), l.getUser().getFullName(),
                l.getUser().getEmail(), l.getPhone(), l.getDesignation(),
                l.getUser().isActive(), l.getCreatedAt()
        );
    }
}
