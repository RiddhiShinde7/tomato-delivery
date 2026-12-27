package com.tomato.support;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.support.SupportDtos.AnsweredBy;
import com.tomato.support.SupportDtos.AskRequest;
import com.tomato.support.SupportDtos.AskResponse;
import com.tomato.tracking.TrackingService;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Not transactional on purpose: a database connection must not be held while waiting for the AI. */
@Service
public class SupportService {

    private final OrderRepository orders;
    private final TrackingService tracking;
    private final SupportTools tools;
    private final AiSupport ai;
    private final TemplateAnswers templates;

    public SupportService(OrderRepository orders, TrackingService tracking, SupportTools tools, AiSupport ai,
                          TemplateAnswers templates) {
        this.orders = orders;
        this.tracking = tracking;
        this.tools = tools;
        this.ai = ai;
        this.templates = templates;
    }

    public AskResponse ask(CurrentUser user, AskRequest request) {
        Long orderId = request.orderId() != null ? request.orderId() : latestOrderOf(user);
        tracking.checkCanTrack(user, orderId);

        Optional<String> aiAnswer = ai.answer(user, orderId, request.question());
        OrderFacts facts = tools.readFacts(orderId);
        return new AskResponse(
                aiAnswer.orElseGet(() -> templates.answer(facts)),
                orderId, facts.tracking().status(), facts.delay().reason(),
                aiAnswer.isPresent() ? AnsweredBy.AI : AnsweredBy.TEMPLATE);
    }

    private Long latestOrderOf(CurrentUser user) {
        return orders.findFirstByCustomerIdOrderByIdDesc(user.id())
                .map(Order::getId)
                .orElseThrow(() -> ApiException.notFound("You have no orders yet"));
    }
}
