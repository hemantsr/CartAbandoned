package com.example.cartabandoned.notification;

import com.example.cartabandoned.campaign.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public void simulateSend(
            Channel channel,
            String userId,
            String cartId,
            String enrollmentId,
            String milestoneId,
            String subject,
            String body
    ) {
        log.info(
                "Simulated notification channel={} userId={} cartId={} enrollmentId={} milestoneId={} subject=\"{}\" body=\"{}\"",
                channel,
                userId,
                cartId,
                enrollmentId,
                milestoneId,
                subject,
                body
        );
    }
}
