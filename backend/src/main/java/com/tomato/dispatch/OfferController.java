package com.tomato.dispatch;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.dispatch.OfferDtos.AcceptedOffer;
import com.tomato.dispatch.OfferDtos.OfferDetailsList;
import com.tomato.dispatch.OfferDtos.OfferList;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/riders/{riderId}/offers")
@PreAuthorize("hasRole('RIDER')")
public class OfferController {

    private final OfferService offerService;

    public OfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping
    public OfferList list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long riderId) {
        checkIsSelf(jwt, riderId);
        return offerService.findOpenOffers(riderId);
    }

    /** The same offers with the addresses, price and deadline, for the rider's screen. */
    @GetMapping("/details")
    public OfferDetailsList listDetails(@AuthenticationPrincipal Jwt jwt, @PathVariable Long riderId) {
        checkIsSelf(jwt, riderId);
        return offerService.findOpenOfferDetails(riderId);
    }

    @PostMapping("/{offerId}/accept")
    public AcceptedOffer accept(@AuthenticationPrincipal Jwt jwt, @PathVariable Long riderId,
                                @PathVariable Long offerId) {
        checkIsSelf(jwt, riderId);
        return offerService.accept(riderId, offerId);
    }

    private void checkIsSelf(Jwt jwt, Long riderId) {
        if (!CurrentUser.from(jwt).id().equals(riderId)) {
            throw ApiException.forbidden("You can only see and accept your own offers");
        }
    }
}
