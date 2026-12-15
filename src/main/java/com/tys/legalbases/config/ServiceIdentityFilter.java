package com.tys.legalbases.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

/**
 * La puerta de legalbases: toda ruta exige {@code X-Service-Identity}.
 *
 * <p>Este servicio guarda la instrucción que gobierna cómo razona el agente —plantillas del
 * inspector, nodos del cerebro, el corpus— y desde la mudanza del OKF sirve escrituras de ese
 * contenido. Sus tres llamadores son servicios: legal, el BFF y el propio arranque.
 *
 * <p>Un filtro y no una lista de rutas protegidas: a una lista se le olvida una. Hoy no exime
 * nada porque no hay actuator ni healthcheck que servir, y mientras no los haya no sobra ninguna
 * ruta — todas sirven datos.
 */
@Slf4j
@Component
public class ServiceIdentityFilter extends OncePerRequestFilter {

    private static final String SERVICE_IDENTITY_HEADER = "X-Service-Identity";

    private final String serviceToken;

    public ServiceIdentityFilter(@Value("${legalbases.service-identity.token:}") String serviceToken) {
        this.serviceToken = serviceToken;
        if (!isConfigured(serviceToken)) {
            announceUnconfigured();
        }
    }

    // Fail closed y fail loud: cerrado y en silencio, el sintoma llega como «el chat dejo de
    // contestar» y hay cuatro servicios que recorrer antes de dar con la causa.
    private static void announceUnconfigured() {
        log.error("legalbases arranca SIN identidad de servicio: la propiedad "
                + "'legalbases.service-identity.token' esta vacia o sin configurar (variable de "
                + "entorno LEGALBASES_SERVICE_IDENTITY_TOKEN). Mientras siga asi este servicio "
                + "RECHAZA TODAS las peticiones con 403, asi que ningun llamador --legal, el BFF "
                + "ni la ingesta-- puede leer ni escribir el conocimiento del despacho.");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (recognized(request.getHeader(SERVICE_IDENTITY_HEADER))) {
            chain.doFilter(request, response);
            return;
        }
        refuse(request, response);
    }

    /** Cuerpo sin una línea del contenido: una negativa no es sitio para filtrar lo negado. */
    private static void refuse(HttpServletRequest request, HttpServletResponse response) {
        log.warn("legalbases=rechazado {} '{}': sin identidad de servicio reconocida",
                request.getMethod(), request.getRequestURI());
        response.setStatus(403);
    }

    private static boolean isConfigured(String token) {
        return Optional.ofNullable(token).filter(value -> !value.isBlank()).isPresent();
    }

    // MessageDigest.isEqual y no String.equals: ese corta en el primer byte distinto, que es lo que
    // deja medir el secreto a base de intentos. Mismo criterio que CaseAccessResolver en legalcase.
    private boolean recognized(String requestToken) {
        return Optional.ofNullable(serviceToken)
                // Un token vacio o sin configurar no abre nada: si no, la ausencia de
                // configuracion seria la llave y un despliegue mal configurado quedaria abierto.
                .filter(configured -> !configured.isBlank())
                .flatMap(configured -> Optional.ofNullable(requestToken)
                        .filter(offered -> !offered.isBlank())
                        .map(offered -> MessageDigest.isEqual(
                                offered.getBytes(StandardCharsets.UTF_8),
                                configured.getBytes(StandardCharsets.UTF_8))))
                .orElse(false);
    }
}
