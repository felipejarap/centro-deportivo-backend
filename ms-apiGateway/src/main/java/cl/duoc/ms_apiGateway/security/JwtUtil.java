package cl.duoc.ms_apiGateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    private Key getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }

    // Comprueba que la firma corresponda y que la credencial siga vigente, sin distinguir su uso.
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    // Verifica firma, vencimiento y que la credencial sirva para acceder a las rutas protegidas.
    public boolean validateAccessToken(String token) {
        try {
            String type = parseClaims(token).get("tokenType", String.class);
            return type == null || "access".equals(type);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    // Verifica firma, vencimiento y que la credencial esté destinada a renovar la sesión.
    public boolean validateRefreshToken(String token) {
        try {
            return "refresh".equals(parseClaims(token).get("tokenType", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    // Estos métodos obtienen la identidad, el identificador y el rol después de validar el JWT.
    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public Long extractIdUsuario(String token) {
        Number id = parseClaims(token).get("idUsuario", Number.class);
        return id != null ? id.longValue() : null;
    }

    public String extractRol(String token) {
        return parseClaims(token).get("rol", String.class);
    }

    private Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
