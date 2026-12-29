package com.stockflow.erp.controller;

import com.stockflow.erp.model.Category;
import com.stockflow.erp.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public String listCategories(@RequestParam(required = false) Long editId, Model model) {
        List<Category> categories = categoryService.findAll();
        Map<Long, Long> productCounts = new HashMap<>();
        for (Category c : categories) {
            productCounts.put(c.getId(), categoryService.countProducts(c.getId()));
        }

        Category categoryForm = (editId != null) ? categoryService.findById(editId) : new Category();

        model.addAttribute("activePage", "categories");
        model.addAttribute("categories", categories);
        model.addAttribute("productCounts", productCounts);
        model.addAttribute("categoryForm", categoryForm);
        return "categories/list";
    }

    @PostMapping("/save")
    public String saveCategory(@Valid @ModelAttribute("categoryForm") Category category,
                               BindingResult result,
                               RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Category name is required.");
            return "redirect:/categories";
        }

        try {
            categoryService.save(category);
            redirectAttributes.addFlashAttribute("successMessage", "Category saved successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/categories";
    }

    @PostMapping("/delete/{id}")
    public String deleteCategory(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            categoryService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", "Category deleted.");
        } catch (IllegalStateException | IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/categories";
    }
}