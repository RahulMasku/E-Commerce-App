package com.ecommerce.auth.api;

import com.ecommerce.auth.security.RsaKeyProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Tag(name = "JWKS", description = "Public JSON Web Key Set for RSA JWT verification")
public class JwksController {

    private final RsaKeyProvider rsaKeyProvider;

    public JwksController(RsaKeyProvider rsaKeyProvider) {
        this.rsaKeyProvider = rsaKeyProvider;
    }

    @GetMapping({"/.well-known/jwks.json", "/api/v1/auth/.well-known/jwks.json"})
    @Operation(summary = "Retrieve public RSA keys in JWKS format")
    public Map<String, Object> jwks() {
        return rsaKeyProvider.getJwkSet();
    }
}
