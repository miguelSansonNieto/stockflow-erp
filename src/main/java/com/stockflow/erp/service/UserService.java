package com.stockflow.erp.service;

import com.stockflow.erp.model.Role;
import com.stockflow.erp.model.User;
import com.stockflow.erp.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<User> findAll() {
        return userRepository.findAllByOrderByFullNameAsc();
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + id));
    }

    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found with email: " + email));
    }

    @Transactional
    public User createUser(String fullName, String email, String rawPassword, Role role) {
        String cleanEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmail(cleanEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }

        User user = new User(
                fullName.trim(),
                cleanEmail,
                passwordEncoder.encode(rawPassword),
                role != null ? role : Role.EMPLOYEE
        );
        return userRepository.save(user);
    }

    @Transactional
    public void toggleActive(Long id, String currentAdminEmail) {
        User user = findById(id);
        if (user.getEmail().equalsIgnoreCase(currentAdminEmail)) {
            throw new IllegalStateException("You cannot deactivate your own account.");
        }
        user.setActive(!user.isActive());
        userRepository.save(user);
    }

    @Transactional
    public void updateRole(Long id, Role newRole, String currentAdminEmail) {
        User user = findById(id);
        if (user.getEmail().equalsIgnoreCase(currentAdminEmail) && newRole != Role.ADMIN) {
            throw new IllegalStateException("You cannot remove your own ADMIN role.");
        }
        user.setRole(newRole);
        userRepository.save(user);
    }
}