package com.ecommerce.gateway.config;

import org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RequestPredicates;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouterFunction<ServerResponse> gatewayRoutes(GatewayProperties props) {
        var r = props.routes();
        return GatewayRouterFunctions.route("auth-service")
                .route(RequestPredicates.path("/api/v1/auth/**"), HandlerFunctions.http())
                .before(BeforeFilterFunctions.uri(r.authUrl()))
                .build()
                .and(GatewayRouterFunctions.route("customer-service")
                        .route(RequestPredicates.path("/api/v1/customers/**"), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.customerUrl()))
                        .build())
                .and(GatewayRouterFunctions.route("product-catalog-service")
                        .route(RequestPredicates.path("/api/v1/products/**")
                                .or(RequestPredicates.path("/api/v1/categories/**")), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.productUrl()))
                        .build())
                .and(GatewayRouterFunctions.route("inventory-service")
                        .route(RequestPredicates.path("/api/v1/inventory/**"), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.inventoryUrl()))
                        .build())
                .and(GatewayRouterFunctions.route("cart-service")
                        .route(RequestPredicates.path("/api/v1/cart/**"), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.cartUrl()))
                        .build())
                .and(GatewayRouterFunctions.route("order-service")
                        .route(RequestPredicates.path("/api/v1/orders/**"), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.orderUrl()))
                        .build())
                .and(GatewayRouterFunctions.route("notification-service")
                        .route(RequestPredicates.path("/api/v1/notifications/**"), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.notificationUrl()))
                        .build())
                .and(GatewayRouterFunctions.route("delivery-service")
                        .route(RequestPredicates.path("/api/v1/delivery/**"), HandlerFunctions.http())
                        .before(BeforeFilterFunctions.uri(r.deliveryUrl()))
                        .build());
    }
}
