package com.talentplatform.brand.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.model.BrandFollow;
import com.talentplatform.brand.repository.BrandFollowRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class BrandFollowerNotificationService {

    private final BrandFollowRepository followRepository;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository vendorNotificationRepository;

    public BrandFollowerNotificationService(
            BrandFollowRepository followRepository,
            UserAccountRepository userAccountRepository,
            VendorNotificationRepository vendorNotificationRepository
    ) {
        this.followRepository = followRepository;
        this.userAccountRepository = userAccountRepository;
        this.vendorNotificationRepository = vendorNotificationRepository;
    }

    public int notifyFollowers(String brandCompanyName, String brandEmail, String title, String message, String category) {
        if (brandEmail == null || brandEmail.isBlank()) {
            return 0;
        }
        List<BrandFollow> followers = followRepository.findByBrandEmailIgnoreCaseOrderByFollowedAtDesc(brandEmail.trim());
        int sent = 0;
        for (BrandFollow follow : followers) {
            if (follow.getFollowerEmail() == null || follow.getFollowerEmail().isBlank()) continue;
            Optional<UserAccount> recipientOpt = userAccountRepository.findByEmailIgnoreCase(follow.getFollowerEmail().trim());
            if (recipientOpt.isPresent()) {
                VendorNotification notif = new VendorNotification(
                        recipientOpt.get(),
                        title != null && !title.isBlank() ? title : (brandCompanyName + " Update"),
                        message,
                        category != null && !category.isBlank() ? category : "BRAND_FOLLOW_UPDATE",
                        null
                );
                vendorNotificationRepository.save(notif);
                sent++;
            }
        }
        return sent;
    }
}
