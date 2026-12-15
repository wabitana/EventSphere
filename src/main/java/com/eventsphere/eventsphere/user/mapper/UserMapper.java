package com.eventsphere.eventsphere.user.mapper;

import com.eventsphere.eventsphere.user.dto.OrganizerProfileResponse;
import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserSummaryResponse toSummary(User user, OrganizerApprovalStatus organizerApprovalStatus) {
        return new UserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.isEmailVerified(),
                organizerApprovalStatus,
                user.getCreatedAt()
        );
    }

    public OrganizerProfileResponse toOrganizerProfileResponse(OrganizerProfile profile) {
        User user = profile.getUser();
        return new OrganizerProfileResponse(
                profile.getId(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                profile.getOrganizationName(),
                profile.getBio(),
                profile.getWebsiteUrl(),
                profile.getContactEmail(),
                profile.getContactPhone(),
                profile.getApprovalStatus(),
                profile.getRejectionReason(),
                profile.getReviewedAt(),
                profile.getCreatedAt()
        );
    }
}
