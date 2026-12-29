package com.stockflow.erp.controller;

import com.stockflow.erp.model.Product;
import com.stockflow.erp.service.ProductService;
import com.stockflow.erp.service.SaleService;
import com.stockflow.erp.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;
import java.util.List;

@Controller
public class DashboardController {

    private final ProductService productService;
    private final SaleService saleService;
    private final UserService userService;

    public DashboardController(ProductService productService,
                               SaleService saleService,
                               UserService userService) {
        this.productService = productService;
        this.saleService = saleService;
        this.userService = userService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        List<Product> lowStockProducts = productService.findLowStock();

        model.addAttribute("activePage", "dashboard");
        model.addAttribute("currentUser", userService.findByEmail(principal.getName()));
        model.addAttribute("activeProductsCount", productService.countActive());
        model.addAttribute("lowStockProducts", lowStockProducts);
        model.addAttribute("lowStockCount", lowStockProducts.size());
        model.addAttribute("todaySalesCount", saleService.findTodaySales().size());
        model.addAttribute("todayRevenue", saleService.calculateTodayRevenue());
        model.addAttribute("totalRevenue", saleService.calculateTotalRevenue());
        model.addAttribute("recentSales", saleService.findRecent());

        return "dashboard";
    }
}