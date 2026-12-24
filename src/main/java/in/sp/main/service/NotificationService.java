package in.sp.main.service;

import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CompanyNotification;
import in.sp.main.repository.CompanyNotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Persists in-app notifications and optionally sends SMTP mail when configured.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final CompanyNotificationRepository notificationRepo;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository vendorNotificationRepository;
    private final ApplicationContext applicationContext;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    public NotificationService(CompanyNotificationRepository notificationRepo,
                               UserAccountRepository userAccountRepository,
                               VendorNotificationRepository vendorNotificationRepository,
                               ApplicationContext applicationContext) {
        this.notificationRepo = notificationRepo;
        this.userAccountRepository = userAccountRepository;
        this.vendorNotificationRepository = vendorNotificationRepository;
        this.applicationContext = applicationContext;
    }

    public void notifyActor(ArtistProfile artist, String title, String message, String type, Long referenceId) {
        if (artist == null || artist.getEmail() == null || artist.getEmail().isBlank()) return;
        String email = artist.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        String safeTitle = title == null ? "Casting Update" : (title.length() > 145 ? title.substring(0, 145) : title);
        String safeMsg = message == null ? "" : (message.length() > 490 ? message.substring(0, 490) : message);
        String safeType = type == null ? "CASTING_UPDATE" : (type.length() > 48 ? type.substring(0, 48) : type);
        userAccountRepository.findByEmailAndRole(email, UserRole.ACTOR)
                .or(() -> userAccountRepository.findByEmailAndRole(email, UserRole.INFLUENCER))
                .ifPresent(user -> vendorNotificationRepository.save(
                        new VendorNotification(user, safeTitle, safeMsg, safeType, referenceId)
                ));
    }

    public void notifyCompany(Long companyId, String recipientEmail, String title, String message) {
        String safeTitle = title == null ? "Studio Update" : (title.length() > 175 ? title.substring(0, 175) : title);
        String safeMessage = message == null ? "" : (message.length() > 495 ? message.substring(0, 495) : message);
        CompanyNotification n = new CompanyNotification();
        n.setCompanyId(companyId);
        n.setTitle(safeTitle);
        n.setMessage(safeMessage);
        n.setReadFlag(false);
        notificationRepo.save(n);

        if (mailEnabled && recipientEmail != null && !recipientEmail.isBlank()) {
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    Class<?> senderClass = Class.forName("org.springframework.mail.javamail.JavaMailSender");
                    Object mailSender = applicationContext.getBeanProvider(senderClass).getIfAvailable();
                    if (mailSender != null) {
                        Class<?> msgClass = Class.forName("org.springframework.mail.SimpleMailMessage");
                        Object msg = msgClass.getDeclaredConstructor().newInstance();
                        msgClass.getMethod("setTo", String.class).invoke(msg, recipientEmail);
                        msgClass.getMethod("setSubject", String.class).invoke(msg, "Entertainment World - " + title);
                        msgClass.getMethod("setText", String.class).invoke(msg, message);
                        senderClass.getMethod("send", msgClass).invoke(mailSender, msg);
                    }
                } catch (Exception ex) {
                    log.warn("Optional email dispatch skipped for {}: {}", recipientEmail, ex.getMessage());
                }
            });
        }
    }
}
