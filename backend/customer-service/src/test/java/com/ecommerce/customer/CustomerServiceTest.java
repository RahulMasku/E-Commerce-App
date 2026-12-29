package com.ecommerce.customer;

import com.ecommerce.customer.api.dto.AddressRequest;
import com.ecommerce.customer.api.dto.CreateProfileRequest;
import com.ecommerce.customer.application.CustomerService;
import com.ecommerce.customer.common.exception.BusinessException;
import com.ecommerce.customer.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private CustomerAddressRepository addressRepository;

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository, addressRepository);
    }

    @Test
    void createProfileRejectsDuplicateUserId() {
        UUID id = UUID.randomUUID();
        when(customerRepository.existsById(id)).thenReturn(true);

        assertThatThrownBy(() -> customerService.createProfile(id,
                new CreateProfileRequest("alice@example.com", "Alice", "+919876543210")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void firstAddressAutomaticallyBecomesDefault() {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer(customerId, "alice@example.com", "Alice", "+919876543210");
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(addressRepository.countByCustomerId(customerId)).thenReturn(0L);
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = customerService.addAddress(customerId, new AddressRequest(
                "Alice", "+919876543210", "123 MG Road", null,
                "Bengaluru", "KA", "IN", "560001", AddressType.HOME, false
        ));

        assertThat(res.isDefault()).isTrue();
    }
}
