package pl.eduevent.catalog.provider;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import pl.eduevent.catalog.model.OrganizerData;
import pl.eduevent.users.api.IUserProfile;

@Component
@Profile("!standalone")
public class ModuleOrganizerProvider implements OrganizerProvider {

    private final IUserProfile userProfile;

    public ModuleOrganizerProvider(IUserProfile userProfile) {
        this.userProfile = userProfile;
    }

    @Override
    public OrganizerData getOrganizer(UUID organizerId) {
        return userProfile.findUserName(organizerId)
                .map(user -> new OrganizerData(
                        user.id(),
                        user.firstName() + " " + user.lastName()
                ))
                .orElseGet(() -> new OrganizerData(
                        organizerId,
                        "Nieznany organizator"
                ));
    }
}