package com.stockflow.erp.controller;

import com.stockflow.erp.model.Sale;
import com.stockflow.erp.model.User;
import com.stockflow.erp.service.ProductService;
import com.stockflow.erp.service.SaleService;
import com.stockflow.erp.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/sales")
public class SaleController {

    private final SaleService saleService;
    private final ProductService productService;
    private final UserService userService;

    public SaleController(SaleService saleService,
                          ProductService productService,
                          UserService userService) {
        this.saleService = saleService;
        this.productService = productService;
        this.userService = userService;
    }

    @GetMapping
    public String listSales(Model model) {
        model.addAttribute("activePage", "sales");
        model.addAttribute("sales", saleService.findAll());
        model.addAttribute("totalRevenue", saleService.calculateTotalRevenue());
        return "sales/list";
    }

    @GetMapping("/new")
    public String showNewSaleForm(Model model) {
        model.addAttribute("activePage", "sales");
        model.addAttribute("availableProducts", productService.findAvailableForSale());
        return "sales/form";
    }

    @PostMapping("/create")
    public String createSale(@RequestParam(required = false) String customerName,
                             @RequestParam(name = "productId", required = false) List<Long> productIds,
                             @RequestParam(name = "quantity", required = false) List<Integer> quantities,
                             Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            User currentUser = userService.findByEmail(principal.getName());
            Sale savedSale = saleService.recordSale(customerName, productIds, quantities, currentUser);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Sale #" + savedSale.getId() + " recorded successfully.");
            return "redirect:/sales/" + savedSale.getId();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/sales/new";
        }
    }

    @GetMapping("/{id}")
    public String viewSaleDetail(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("activePage", "sales");
            model.addAttribute("sale", saleService.findById(id));
            return "sales/detail";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/sales";
        }
    }
}