package co.techo.portal.identity.alb;

import java.security.interfaces.ECPublicKey;
import java.util.LinkedHashMap;
import java.util.Map;

public class CachingAlbPublicKeySource implements AlbPublicKeySource {

    private static final int CAPACITY = 16;

    private final AlbPublicKeySource origin;
    private final Map<String, ECPublicKey> keys = new LinkedHashMap<>(CAPACITY, 0.75f, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ECPublicKey> eldest) {
            return size() > CAPACITY;
        }
    };

    public CachingAlbPublicKeySource(AlbPublicKeySource origin) {
        this.origin = origin;
    }

    @Override
    public ECPublicKey publicKey(String keyId) {
        synchronized (keys) {
            ECPublicKey cached = keys.get(keyId);
            if (cached != null) {
                return cached;
            }
        }
        ECPublicKey fetched = origin.publicKey(keyId);
        synchronized (keys) {
            keys.put(keyId, fetched);
        }
        return fetched;
    }
}
