package com.library.service;

import com.library.dto.UserDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private LibrarianRepository librarianRepository;

    @Mock
    private BookIssueRepository bookIssueRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private Role studentRole;
    private User activeUser;
    private Student activeStudent;

    @BeforeEach
    void setUp() {
        studentRole = new Role(RoleName.ROLE_STUDENT);
        studentRole.setId(3L);

        activeUser = new User();
        activeUser.setId(15L);
        activeUser.setEmail("student15@library.edu");
        activeUser.setFirstName("Rohan");
        activeUser.setLastName("Verma");
        activeUser.setActive(true);
        activeUser.setRoles(Set.of(studentRole));

        activeStudent = new Student();
        activeStudent.setId(5L);
        activeStudent.setUser(activeUser);
        activeStudent.setStudentCode("STU-UNIT0005");
        activeStudent.setMembershipStatus(MembershipStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should reject duplicate email when registering student")
    void testCreateStudent_DuplicateEmail_ThrowsException() {
        UserDtos.StudentCreateRequest req = new UserDtos.StudentCreateRequest(
                "Rohan", "Verma", "student15@library.edu", "Password@123",
                "9999999999", "CSE", "4th", "Hostel 1"
        );
        when(userRepository.existsByEmailIgnoreCase("student15@library.edu")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> userService.createStudent(req));
        verify(studentRepository, never()).save(any(Student.class));
    }

    @Test
    @DisplayName("Should register student with BCrypt hash and unique membership code")
    void testCreateStudent_Success() {
        UserDtos.StudentCreateRequest req = new UserDtos.StudentCreateRequest(
                "Ananya", "Roy", "Ananya.Roy@Library.Edu", "Password@123",
                "9876543210", "ECE", "2nd", "Campus B"
        );
        when(userRepository.existsByEmailIgnoreCase("ananya.roy@library.edu")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_STUDENT)).thenReturn(Optional.of(studentRole));
        when(passwordEncoder.encode("Password@123")).thenReturn("$2a$10$encoded");
        when(studentRepository.existsByStudentCode(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(99L);
            return u;
        });
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> {
            Student s = inv.getArgument(0);
            s.setId(44L);
            return s;
        });

        UserDtos.StudentResponse res = userService.createStudent(req);

        assertEquals("ananya.roy@library.edu", res.email());
        assertTrue(res.studentCode().startsWith("STU-"));
        assertEquals(MembershipStatus.ACTIVE, res.membershipStatus());
        assertTrue(res.active());
    }

    @Test
    @DisplayName("Should block student deactivation while unreturned book loans exist")
    void testDeleteStudent_WithActiveLoans_ThrowsException() {
        when(studentRepository.findById(5L)).thenReturn(Optional.of(activeStudent));
        when(bookIssueRepository.countByStudentIdAndStatusIn(eq(5L), any())).thenReturn(2L);

        assertThrows(BadRequestException.class, () -> userService.deleteStudent(5L));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException for nonexistent user toggle")
    void testToggleUserActive_NotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> userService.toggleUserActive(999L, false));
    }
}
