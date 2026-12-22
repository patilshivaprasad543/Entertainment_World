package in.sp.main.service;

import in.sp.main.entity.ArtistFolder;
import in.sp.main.entity.SubscriptionPass;
import in.sp.main.repository.ArtistFolderRepository;
import in.sp.main.repository.SubscriptionPassRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds the 3 Casting Subscription Pass catalog tiers and provides default artist folders
 * for newly onboarded Casting Companies. Demo casting studios and sample artist profiles are
 * intentionally excluded so all casting workflows use real accounts.
 */
@Component
public class DataSeedService implements CommandLineRunner {

    private final SubscriptionPassRepository passRepo;
    private final ArtistFolderRepository folderRepo;

    public DataSeedService(SubscriptionPassRepository passRepo,
                           ArtistFolderRepository folderRepo) {
        this.passRepo = passRepo;
        this.folderRepo = folderRepo;
    }

    @Override
    public void run(String... args) {
        seedPasses();
    }

    private void seedPasses() {
        SubscriptionPass p1 = upsertPass(
                "PASS_1_CONTACT",
                "Contact View Pass",
                "10% below market • Ideal for one-time projects",
                null,
                3150,
                1,
                65,
                "65 / month",
                200,
                "200 / month",
                75,
                0,
                "—",
                "—",
                1
        );

        SubscriptionPass p2 = upsertPass(
                "PASS_2_PROMOTION",
                "Project Promotion Pass",
                "10% below market • Get up to 10x more artist applications",
                null,
                4050,
                1,
                250,
                "All applications of Promoted Project",
                1000,
                "All applications of Promoted Project",
                150,
                1,
                "1",
                "—",
                2
        );

        SubscriptionPass p3 = upsertPass(
                "PASS_3_SUBSCRIPTION",
                "Subscription Pass",
                "10% below market • Contact View, Project Promotion & Unlimited Benefits",
                "Recommended • 10% Below Market",
                13500,
                3,
                1800,
                "600 / month",
                -1,
                "Unlimited",
                2500,
                2,
                "2 / quarter",
                "Priority Supported",
                3
        );

        passRepo.saveAll(List.of(p1, p2, p3));
    }

    private SubscriptionPass upsertPass(
            String passCode,
            String passName,
            String subtitle,
            String badgeText,
            int basePriceInr,
            int defaultMonths,
            int contactViewsLimit,
            String contactViewsLabel,
            int portfolioViewsLimit,
            String portfolioViewsLabel,
            int inviteAuditionLimit,
            int projectPromotionQuota,
            String projectPromotionLabel,
            String callbackSupport,
            int displayOrder) {
        var existingOpt = passRepo.findByPassCode(passCode);
        if (existingOpt.isPresent()) {
            return existingOpt.get();
        }
        SubscriptionPass pass = new SubscriptionPass();
        pass.setPassCode(passCode);
        pass.setPassName(passName);
        pass.setSubtitle(subtitle);
        pass.setBadgeText(badgeText);
        pass.setBasePriceInr(basePriceInr);
        pass.setDefaultMonths(defaultMonths);
        pass.setContactViewsLimit(contactViewsLimit);
        pass.setContactViewsLabel(contactViewsLabel);
        pass.setPortfolioViewsLimit(portfolioViewsLimit);
        pass.setPortfolioViewsLabel(portfolioViewsLabel);
        pass.setInviteAuditionLimit(inviteAuditionLimit);
        pass.setZeroCommission(true);
        pass.setOrganiseFolders(true);
        pass.setSocialShare(true);
        pass.setProjectPromotionQuota(projectPromotionQuota);
        pass.setProjectPromotionLabel(projectPromotionLabel);
        pass.setCallbackSupport(callbackSupport);
        pass.setDisplayOrder(displayOrder);
        return pass;
    }

    public List<ArtistFolder> createDefaultFolders(Long companyId) {
        if (!folderRepo.findByCompanyIdOrderByIdAsc(companyId).isEmpty()) {
            return folderRepo.findByCompanyIdOrderByIdAsc(companyId);
        }
        List<String> names = List.of("Actors / Models", "Writers", "Anchors / VO Artist", "Photographers", "Singers");
        return names.stream().map(name -> {
            ArtistFolder f = new ArtistFolder();
            f.setCompanyId(companyId);
            f.setFolderName(name);
            return folderRepo.save(f);
        }).toList();
    }
}
