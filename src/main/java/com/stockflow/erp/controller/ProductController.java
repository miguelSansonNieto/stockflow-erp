package com.stockflow.erp.controller;

import com.stockflow.erp.model.Product;
import com.stockflow.erp.model.User;
import com.stockflow.erp.service.CategoryService;
import com.stockflow.erp.service.ProductService;
import com.stockflow.erp.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;
    private final CategoryService categoryService;
    private final UserService userService;

    public ProductController(ProductService productService,
                             CategoryService categoryService,
                             UserService userService) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.userService = userService;
    }

    @GetMapping
    public String listProducts(@RequestParam(required = false) String keyword,
                               @RequestParam(required = false) Long categoryId,
                               @RequestParam(defaultValue = "false") boolean includeInactive,
                               Model model) {
        model.addAttribute("activePage", "products");
        model.addAttribute("products", productService.search(keyword, categoryId, includeInactive));
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("includeInactive", includeInactive);
        return "products/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("activePage", "products");
        model.addAttribute("product", new Product());
        model.addAttribute("categories", categoryService.findAll());
        return "products/form";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("activePage", "products");
            model.addAttribute("product", productService.findById(id));
            model.addAttribute("categories", categoryService.findAll());
            return "products/form";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/products";
        }
    }

    @PostMapping("/save")
    public String saveProduct(@Valid @ModelAttribute("product") Product product,
                              BindingResult result,
                              Principal principal,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("activePage", "products");
            model.addAttribute("categories", categoryService.findAll());
            return "products/form";
        }

        try {
            User currentUser = userService.findByEmail(principal.getName());
            productService.saveProduct(product, currentUser);
            redirectAttributes.addFlashAttribute("successMessage", "Product saved successfully.");
            return "redirect:/products";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("activePage", "products");
            model.addAttribute("categories", categoryService.findAll());
            model.addAttribute("errorMessage", ex.getMessage());
            return "products/form";
        }
    }

    @PostMapping("/deactivate/{id}")
    public String deactivateProduct(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            productService.setActive(id, false);
            redirectAttributes.addFlashAttribute("successMessage", "Product deactivated.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/products";
    }

    @PostMapping("/activate/{id}")
    public String activateProduct(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            productService.setActive(id, true);
            redirectAttributes.addFlashAttribute("successMessage", "Product reactivated.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/products";
    }
}