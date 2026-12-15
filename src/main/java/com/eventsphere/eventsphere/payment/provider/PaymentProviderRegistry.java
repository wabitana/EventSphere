package com.eventsphere.eventsphere.payment.provider;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves configured {@link PaymentProvider} adapters by {@link PaymentProviderType}.
 */
@Component
public class PaymentProviderRegistry {

    private final Map<PaymentProviderType, PaymentProvider> providers = new EnumMap<>(PaymentProviderType.class);

    public PaymentProviderRegistry(List<PaymentProvider> providerList) {
        for (PaymentProvider provider : providerList) {
            providers.put(provider.providerType(), provider);
        }
    }

    public PaymentProvider getRequiredAvailableProvider(PaymentProviderType type) {
        PaymentProvider provider = getProvider(type);
        if (!provider.isAvailable()) {
            throw new BadRequestException("Payment provider " + type + " is currently unavailable");
        }
        return provider;
    }

    public PaymentProvider getProvider(PaymentProviderType type) {
        PaymentProvider provider = providers.get(type);
        if (provider == null) {
            throw new BadRequestException("Unsupported payment provider: " + type);
        }
        return provider;
    }
}
