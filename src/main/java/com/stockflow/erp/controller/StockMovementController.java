package com.stockflow.erp.controller;

import com.stockflow.erp.model.MovementType;
import com.stockflow.erp.model.User;
import com.stockflow.erp.service.ProductService;
import com.stockflow.erp.service.StockMovementService;
import com.stockflow.erp.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/stock")
public class StockMovementController {

    private final StockMovementService stockMovementService;
    private final ProductService productService;
    private final UserService userService;

    public StockMovementController(StockMovementService stockMovementService,
                                   ProductService productService,
                                   UserService userService) {
        this.stockMovementService = stockMovementService;
        this.productService = productService;
        this.userService = userService;
    }

    @GetMapping
    public String listMovements(@RequestParam(required = false) Long productId,
                                @RequestParam(required = false) MovementType type,
                                Model model) {
        model.addAttribute("activePage", "stock");
        model.addAttribute("movements", stockMovementService.filter(productId, type));
        model.addAttribute("products", productService.findAll());
        model.addAttribute("activeProducts", productService.findAllActive());
        model.addAttribute("movementTypes", MovementType.values());
        model.addAttribute("selectedProductId", productId);
        model.addAttribute("selectedType", type);
        return "stock/list";
    }

    @PostMapping("/adjust")
    public String recordAdjustment(@RequestParam Long productId,
                                   @RequestParam MovementType type,
                                   @RequestParam int quantityDelta,
                                   @RequestParam(required = false) String reason,
                                   Principal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            User currentUser = userService.findByEmail(principal.getName());
            stockMovementService.recordManualMovement(productId, type, quantityDelta, reason, currentUser);
            redirectAttributes.addFlashAttribute("successMessage", "Stock movement recorded successfully.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/stock";
    }
}