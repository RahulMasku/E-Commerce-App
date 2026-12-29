package com.ecommerce.customer.api;

import com.ecommerce.customer.api.dto.*;
import com.ecommerce.customer.application.CustomerService;
import com.ecommerce.customer.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Customers", description = "Customer profile and delivery address management")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping("/me")
    @Operation(summary = "Create profile for the authenticated customer")
    public ResponseEntity<ApiResponse<CustomerResponse>> createMyProfile(
            Authentication authentication,
            @Valid @RequestBody CreateProfileRequest request) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(customerService.createProfile(userId, request), "Profile created"));
    }

    @GetMapping("/me")
    @Operation(summary = "View own customer profile")
    public ResponseEntity<ApiResponse<CustomerResponse>> getMyProfile(Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomer(userId)));
    }

    @PutMapping("/me")
    @Operation(summary = "Update own customer profile")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateMyProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest request) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(customerService.updateProfile(userId, request), "Profile updated"));
    }

    @PutMapping("/me/contact")
    @Operation(summary = "Update own contact information")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateMyContact(
            Authentication authentication,
            @Valid @RequestBody UpdateContactRequest request) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(customerService.updateContact(userId, request), "Contact updated"));
    }

    @GetMapping("/me/addresses")
    @Operation(summary = "List all delivery addresses for the authenticated customer")
    public ResponseEntity<ApiResponse<List<AddressResponse>>> listMyAddresses(Authentication authentication) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(customerService.listAddresses(userId)));
    }

    @PostMapping("/me/addresses")
    @Operation(summary = "Add a new delivery address")
    public ResponseEntity<ApiResponse<AddressResponse>> addMyAddress(
            Authentication authentication,
            @Valid @RequestBody AddressRequest request) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(customerService.addAddress(userId, request), "Address added"));
    }

    @PutMapping("/me/addresses/{addressId}")
    @Operation(summary = "Update an existing delivery address")
    public ResponseEntity<ApiResponse<AddressResponse>> updateMyAddress(
            Authentication authentication,
            @PathVariable UUID addressId,
            @Valid @RequestBody AddressRequest request) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(
                customerService.updateAddress(userId, addressId, request), "Address updated"));
    }

    @PatchMapping("/me/addresses/{addressId}/default")
    @Operation(summary = "Set an address as the default delivery address")
    public ResponseEntity<ApiResponse<AddressResponse>> setDefaultAddress(
            Authentication authentication,
            @PathVariable UUID addressId) {
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(
                customerService.setDefaultAddress(userId, addressId), "Default address updated"));
    }

    @DeleteMapping("/me/addresses/{addressId}")
    @Operation(summary = "Delete a delivery address")
    public ResponseEntity<ApiResponse<Void>> deleteMyAddress(
            Authentication authentication,
            @PathVariable UUID addressId) {
        UUID userId = UUID.fromString(authentication.getName());
        customerService.deleteAddress(userId, addressId);
        return ResponseEntity.ok(ApiResponse.ok(null, "Address deleted"));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all customers (ADMIN only)")
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> listAllCustomers(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.listAllCustomers(pageable)));
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("hasAnyRole('ADMIN','INTERNAL')")
    @Operation(summary = "Retrieve customer details by ID (ADMIN or Internal)")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomerById(@PathVariable UUID customerId) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomer(customerId)));
    }

    @GetMapping("/{customerId}/addresses/{addressId}")
    @PreAuthorize("hasAnyRole('ADMIN','INTERNAL') or #customerId.toString() == authentication.name")
    @Operation(summary = "Retrieve a customer's specific address (Owner, ADMIN, or Internal)")
    public ResponseEntity<ApiResponse<AddressResponse>> getCustomerAddress(
            @PathVariable UUID customerId,
            @PathVariable UUID addressId) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getAddress(customerId, addressId)));
    }

    @PatchMapping("/{customerId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update customer account status (ADMIN only)")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateCustomerStatus(
            @PathVariable UUID customerId,
            @Valid @RequestBody UpdateCustomerStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                customerService.updateCustomerStatus(customerId, request.status()),
                "Customer status updated"));
    }
}
