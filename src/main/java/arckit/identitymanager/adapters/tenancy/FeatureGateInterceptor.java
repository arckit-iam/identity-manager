// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import arckit.identitymanager.domain.port.CompanyFeatures;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Devant les contrôleurs : refuse les routes d'une fonction que l'entreprise de l'appelant n'a pas. */
public class FeatureGateInterceptor implements HandlerInterceptor {

    private final CompanyFeatures features;

    public FeatureGateInterceptor(CompanyFeatures features) {
        this.features = features;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RequiresFeature required = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), RequiresFeature.class);
        if (required == null) {
            required = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequiresFeature.class);
        }
        if (required == null) {
            return true;
        }
        try {
            if (features.isEnabled(CompanyContext.current(), required.value())) {
                return true;
            }
        } catch (CompanyFeaturesUnavailableException e) {
            write(response, HttpStatus.SERVICE_UNAVAILABLE, "{\"code\":\"FEATURES_UNAVAILABLE\"}");
            return false;
        }
        write(response, HttpStatus.FORBIDDEN, "{\"code\":\"FEATURE_DISABLED\",\"feature\":\"" + required.value() + "\"}");
        return false;
    }

    private static void write(HttpServletResponse response, HttpStatus status, String body) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }
}
