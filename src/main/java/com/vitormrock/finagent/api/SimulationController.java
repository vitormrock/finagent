package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.PurchaseSimulationResult;
import com.vitormrock.finagent.domain.SalarySimulationResult;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST enxuto para simulações financeiras ("Posso comprar?" e aumento salarial).
 */
@RestController
@RequestMapping("/api/simulate")
@Validated
public class SimulationController {

    private final BudgetSimulatorService simulatorService;

    public SimulationController(BudgetSimulatorService simulatorService) {
        this.simulatorService = simulatorService;
    }

    @PostMapping("/purchase")
    public PurchaseSimulationResponse simulatePurchase(@Valid @RequestBody PurchaseSimulationRequest request) {
        PurchaseSimulationResult result = simulatorService.simulatePurchase(
                request.yearMonth(),
                request.description(),
                request.amount(),
                request.scope()
        );
        return PurchaseSimulationResponse.fromDomain(result);
    }

    @PostMapping("/salary")
    public SalarySimulationResponse simulateSalary(@Valid @RequestBody SalarySimulationRequest request) {
        SalarySimulationResult result = simulatorService.simulateSalaryIncrease(
                request.yearMonth(),
                request.newUserSalary(),
                request.newMotherCashIncome(),
                Boolean.TRUE.equals(request.removeBankDiscount()),
                Boolean.TRUE.equals(request.excludeInstallments())
        );
        return SalarySimulationResponse.fromDomain(result);
    }
}
