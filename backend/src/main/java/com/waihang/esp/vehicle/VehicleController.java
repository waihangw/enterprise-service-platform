package com.waihang.esp.vehicle;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {
    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse create(@Valid @RequestBody CreateVehicleRequest request) {
        return VehicleResponse.from(vehicleService.create(request.customerId(), request.plateNumber(),
                request.make(), request.model(), request.year()));
    }

    @GetMapping
    public List<VehicleResponse> findAll() {
        return vehicleService.findAll().stream().map(VehicleResponse::from).toList();
    }

    public record CreateVehicleRequest(
            @NotNull Long customerId,
            @NotBlank @Size(max = 16) @Pattern(regexp = "[A-Za-z0-9 ]+", message = "must contain only letters, digits and spaces")
            String plateNumber,
            @NotBlank @Size(max = 60) String make,
            @NotBlank @Size(max = 60) String model,
            @NotNull @Min(1900) @Max(2100) Integer year) {}

    public record VehicleResponse(Long id, Long customerId, String customerName, String plateNumber,
            String make, String model, int year) {
        static VehicleResponse from(Vehicle vehicle) {
            return new VehicleResponse(vehicle.getId(), vehicle.getCustomer().getId(),
                    vehicle.getCustomer().getName(), vehicle.getPlateNumber(), vehicle.getMake(),
                    vehicle.getModel(), vehicle.getYear());
        }
    }
}
