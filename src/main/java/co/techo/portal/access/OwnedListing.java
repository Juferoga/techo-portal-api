package co.techo.portal.access;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.upstream.UpstreamFailureException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

public final class OwnedListing<T extends Owned> {

    private static final int MAX_PAGES = 20;

    private final BiFunction<Map<String, String>, PageRequest, Page<T>> source;
    private final Function<T, String> identifier;
    private final Comparator<T> order;

    public OwnedListing(
            BiFunction<Map<String, String>, PageRequest, Page<T>> source,
            Function<T, String> identifier,
            Comparator<T> order) {
        this.source = source;
        this.identifier = identifier;
        this.order = order;
    }

    public Page<T> page(Caller caller, List<Party> parties, Map<String, String> filters, PageRequest request) {
        if (parties.size() == 1) {
            return fetch(caller, parties.getFirst(), filters, request);
        }
        List<T> merged = merge(parties.stream()
                .flatMap(party -> every(caller, party, filters).stream())
                .toList());
        List<T> slice = merged.stream().skip(request.offset()).limit(request.size()).toList();
        return Page.of(slice, request, merged.size());
    }

    public List<T> every(Caller caller, Party party, Map<String, String> filters) {
        List<T> items = new ArrayList<>();
        for (int number = 0; number < MAX_PAGES; number++) {
            Page<T> page = fetch(caller, party, filters, new PageRequest(number, PageRequest.MAX_SIZE));
            items.addAll(page.items());
            if (page.items().isEmpty() || items.size() >= page.total()) {
                return items;
            }
        }
        throw new UpstreamFailureException("listing exceeds " + MAX_PAGES + " pages");
    }

    public List<T> merge(Collection<T> items) {
        Map<String, T> unique = new LinkedHashMap<>();
        items.forEach(item -> unique.putIfAbsent(identifier.apply(item), item));
        return unique.values().stream().sorted(order).toList();
    }

    private Page<T> fetch(Caller caller, Party party, Map<String, String> filters, PageRequest request) {
        Map<String, String> query = new LinkedHashMap<>(filters);
        query.put(party.filterName(), caller.userId());
        Page<T> page = source.apply(query, request);
        if (!page.items().stream().allMatch(item -> caller.isParty(item, party))) {
            throw new UpstreamFailureException("listing returned items outside the " + party.filterName() + " filter");
        }
        return page;
    }
}
