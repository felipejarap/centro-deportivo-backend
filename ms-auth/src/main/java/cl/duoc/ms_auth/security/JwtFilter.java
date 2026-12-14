package cl.duoc.ms_auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // También protege las llamadas que llegan directamente a este servicio: la puerta de
        // enlace aplica una comprobación equivalente antes de reenviar las solicitudes.
        String authHeader = request.getHeader("Authorization");

        // Si no viene una credencial en el formato esperado, continúa para que las reglas de
        // seguridad permitan las rutas públicas y rechacen las protegidas.
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.debug("Request sin token: {}", request.getRequestURI());
            filterChain.doFilter(request, response);
            return;
        }

        // Separa la credencial del prefijo del encabezado para poder verificar el JWT.
        String token = authHeader.substring(7);

        // La credencial de renovación solo se admite en su ruta; las demás solicitudes requieren
        // una credencial de acceso.
        boolean refreshRequest = HttpMethod.POST.matches(request.getMethod())
                && "/api/v1/auth/refresh".equals(request.getRequestURI());
        boolean validToken = refreshRequest
                ? jwtUtil.validateRefreshToken(token)
                : jwtUtil.validateAccessToken(token);
        if (!validToken) {
            log.warn("Token inválido o expirado en: {}", request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("Token inválido o expirado");
            return;
        }

        // Una vez verificada la firma, incorpora la identidad y el rol al contexto de seguridad
        // para que los componentes posteriores sepan quién realiza la solicitud.
        String username = jwtUtil.extractUsername(token);
        String rol = jwtUtil.extractRol(token);
        log.debug("Token válido para usuario: {} con rol: {}", username, rol);

        List<GrantedAuthority> authorities = (rol != null && !rol.isBlank())
                ? List.of(new SimpleGrantedAuthority("ROLE_" + rol.toUpperCase()))
                : List.of();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        username,
                        null,
                        authorities
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Continúa con la cadena de seguridad: la identidad ya quedó disponible para la solicitud.
        filterChain.doFilter(request, response);
    }
}