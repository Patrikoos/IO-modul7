package pl.eduevent.notification.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

/**
 * Spełniony, gdy ustawiono niepusty adres serwera SMTP. Pusta wartość (domyślna) zostawia stub logujący.
 */
class SmtpConfiguredCondition implements Condition {

    static final String HOST_PROPERTY = "eduevent.notifications.email.smtp.host";

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        return StringUtils.hasText(context.getEnvironment().getProperty(HOST_PROPERTY));
    }
}
