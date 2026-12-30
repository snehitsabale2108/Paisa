package com.paisa.common;

import com.paisa.config.PaisaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Sends email when MAIL_USER is set. Otherwise the message is printed in the backend window. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final PaisaProperties props;

    public MailService(ObjectProvider<JavaMailSender> sender, PaisaProperties props) {
        this.sender = sender;
        this.props = props;
    }

    public boolean enabled() {
        return props.mailFrom() != null && !props.mailFrom().isBlank();
    }

    @Async
    public void send(String to, String subject, String text) {
        JavaMailSender mail = enabled() ? sender.getIfAvailable() : null;
        if (mail == null) {
            log.info("Email is not set up, so here is the message for {}:\n{}\n{}", to, subject, text);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(props.mailFrom());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mail.send(message);
        } catch (RuntimeException e) {
            log.warn("Email to {} could not be sent: {}", to, e.getMessage());
        }
    }
}
