package com.stockflow.erp.controller;

import com.stockflow.erp.model.Role;
import com.stockflow.erp.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String listUsers(Model model, Principal principal) {
        model.addAttribute("activePage", "users");
        model.addAttribute("users", userService.findAll());
        model.addAttribute("roles", Role.values());
        model.addAttribute("currentEmail", principal.getName());
        return "users/list";
    }

    @PostMapping("/create")
    public String createUser(@RequestParam String fullName,
                             @RequestParam String email,
                             @RequestParam String password,
                             @RequestParam Role role,
                             RedirectAttributes redirectAttributes) {
        try {
            userService.createUser(fullName, email, password, role);
            redirectAttributes.addFlashAttribute("successMessage", "User account created successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/toggle/{id}")
    public String toggleUserActive(@PathVariable Long id,
                                   Principal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            userService.toggleActive(id, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "User status updated.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/role/{id}")
    public String updateUserRole(@PathVariable Long id,
                                 @RequestParam Role role,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes) {
        try {
            userService.updateRole(id, role, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "User role updated.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/users";
    }
}