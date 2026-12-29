package com.ecommerce.customer.application;

import com.ecommerce.customer.api.dto.*;
import com.ecommerce.customer.common.exception.BusinessException;
import com.ecommerce.customer.common.exception.ResourceNotFoundException;
import com.ecommerce.customer.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository addressRepository;

    public CustomerService(
            CustomerRepository customerRepository,
            CustomerAddressRepository addressRepository) {
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
    }

    @Transactional
    public CustomerResponse createProfile(UUID userId, CreateProfileRequest request) {
        if (customerRepository.existsById(userId)) {
            throw new BusinessException("Customer profile already exists", HttpStatus.CONFLICT);
        }
        String normalizedEmail = request.email().trim().toLowerCase();
        if (customerRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException("Email is already associated with another customer", HttpStatus.CONFLICT);
        }

        Customer customer = new Customer(
                userId,
                normalizedEmail,
                request.fullName().trim(),
                request.phoneNumber()
        );
        customerRepository.save(customer);
        log.info("Created customer profile customerId={}", userId);
        return toCustomerResponse(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(UUID customerId) {
        Customer customer = findCustomerOrThrow(customerId);
        return toCustomerResponse(customer);
    }

    @Transactional
    public CustomerResponse updateProfile(UUID customerId, UpdateProfileRequest request) {
        Customer customer = findCustomerOrThrow(customerId);
        customer.setFullName(request.fullName().trim());
        if (request.phoneNumber() != null) {
            customer.setPhoneNumber(request.phoneNumber());
        }
        customerRepository.save(customer);
        return toCustomerResponse(customer);
    }

    @Transactional
    public CustomerResponse updateContact(UUID customerId, UpdateContactRequest request) {
        Customer customer = findCustomerOrThrow(customerId);
        customer.setPhoneNumber(request.phoneNumber());
        customerRepository.save(customer);
        return toCustomerResponse(customer);
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> listAddresses(UUID customerId) {
        findCustomerOrThrow(customerId);
        return addressRepository.findAllByCustomerIdOrderByIsDefaultDescCreatedAtAsc(customerId)
                .stream()
                .map(this::toAddressResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AddressResponse getAddress(UUID customerId, UUID addressId) {
        CustomerAddress address = addressRepository.findByIdAndCustomerId(addressId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        return toAddressResponse(address);
    }

    @Transactional
    public AddressResponse addAddress(UUID customerId, AddressRequest request) {
        findCustomerOrThrow(customerId);
        boolean shouldBeDefault = request.isDefault() || addressRepository.countByCustomerId(customerId) == 0;
        if (shouldBeDefault) {
            addressRepository.clearDefaultForCustomer(customerId);
        }

        CustomerAddress address = new CustomerAddress(
                UUID.randomUUID(),
                customerId,
                request.fullName().trim(),
                request.phoneNumber().trim(),
                request.addressLine1().trim(),
                request.addressLine2() != null ? request.addressLine2().trim() : null,
                request.city().trim(),
                request.state().trim(),
                request.country().trim(),
                request.postalCode().trim(),
                request.addressType(),
                shouldBeDefault
        );
        addressRepository.save(address);
        log.info("Added address addressId={} customerId={}", address.getId(), customerId);
        return toAddressResponse(address);
    }

    @Transactional
    public AddressResponse updateAddress(UUID customerId, UUID addressId, AddressRequest request) {
        CustomerAddress address = addressRepository.findByIdAndCustomerId(addressId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));

        if (request.isDefault() && !address.isDefault()) {
            addressRepository.clearDefaultForCustomer(customerId);
        }

        address.setFullName(request.fullName().trim());
        address.setPhoneNumber(request.phoneNumber().trim());
        address.setAddressLine1(request.addressLine1().trim());
        address.setAddressLine2(request.addressLine2() != null ? request.addressLine2().trim() : null);
        address.setCity(request.city().trim());
        address.setState(request.state().trim());
        address.setCountry(request.country().trim());
        address.setPostalCode(request.postalCode().trim());
        address.setAddressType(request.addressType());
        if (request.isDefault()) {
            address.setDefault(true);
        }

        addressRepository.save(address);
        return toAddressResponse(address);
    }

    @Transactional
    public AddressResponse setDefaultAddress(UUID customerId, UUID addressId) {
        CustomerAddress address = addressRepository.findByIdAndCustomerId(addressId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        addressRepository.clearDefaultForCustomer(customerId);
        address.setDefault(true);
        addressRepository.save(address);
        return toAddressResponse(address);
    }

    @Transactional
    public void deleteAddress(UUID customerId, UUID addressId) {
        CustomerAddress address = addressRepository.findByIdAndCustomerId(addressId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        boolean wasDefault = address.isDefault();
        addressRepository.delete(address);

        if (wasDefault) {
            addressRepository.findAllByCustomerIdOrderByIsDefaultDescCreatedAtAsc(customerId)
                    .stream()
                    .findFirst()
                    .ifPresent(next -> {
                        next.setDefault(true);
                        addressRepository.save(next);
                    });
        }
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> listAllCustomers(Pageable pageable) {
        return customerRepository.findAll(pageable).map(this::toCustomerResponse);
    }

    @Transactional
    public CustomerResponse updateCustomerStatus(UUID customerId, CustomerStatus status) {
        Customer customer = findCustomerOrThrow(customerId);
        customer.setStatus(status);
        customerRepository.save(customer);
        log.info("Updated customer status customerId={} status={}", customerId, status);
        return toCustomerResponse(customer);
    }

    private Customer findCustomerOrThrow(UUID customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
    }

    private CustomerResponse toCustomerResponse(Customer c) {
        return new CustomerResponse(
                c.getId(), c.getEmail(), c.getFullName(), c.getPhoneNumber(),
                c.getStatus(), c.getCreatedAt(), c.getUpdatedAt()
        );
    }

    private AddressResponse toAddressResponse(CustomerAddress a) {
        return new AddressResponse(
                a.getId(), a.getCustomerId(), a.getFullName(), a.getPhoneNumber(),
                a.getAddressLine1(), a.getAddressLine2(), a.getCity(), a.getState(),
                a.getCountry(), a.getPostalCode(), a.getAddressType(), a.isDefault(),
                a.getCreatedAt(), a.getUpdatedAt()
        );
    }
}
