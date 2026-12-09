package app.roadrage;

import android.content.Context;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.nearby.Nearby;
import com.google.android.gms.nearby.connection.AdvertisingOptions;
import com.google.android.gms.nearby.connection.ConnectionInfo;
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback;
import com.google.android.gms.nearby.connection.ConnectionResolution;
import com.google.android.gms.nearby.connection.ConnectionsClient;
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes;
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo;
import com.google.android.gms.nearby.connection.DiscoveryOptions;
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback;
import com.google.android.gms.nearby.connection.Payload;
import com.google.android.gms.nearby.connection.PayloadCallback;
import com.google.android.gms.nearby.connection.PayloadTransferUpdate;
import com.google.android.gms.nearby.connection.Strategy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class NearbyRadio {
    static final int MAX_CLIP_BYTES = 28_000;
    private static final String SERVICE_ID = "app.roadrage.voice.v1";
    private static final Strategy STRATEGY = Strategy.P2P_CLUSTER;

    interface Listener {
        void onRadioChanged();
        void onClip(String nickname, byte[] audio);
        void onStatus(String message);
    }

    private final ConnectionsClient client;
    private final Listener listener;
    private Session session;

    NearbyRadio(Context context, Listener listener) {
        client = Nearby.getConnectionsClient(context);
        this.listener = listener;
    }

    boolean isTunedIn() {
        return session != null;
    }

    boolean isReady() {
        return session != null && session.ready;
    }

    String nickname() {
        return session == null ? "" : session.nickname;
    }

    int peers() {
        return session == null ? 0 : session.connected.size();
    }

    void tuneIn() {
        if (session != null) return;
        Session next = new Session();
        session = next;
        listener.onRadioChanged();
        client.startAdvertising(next.nickname, SERVICE_ID, next.connections,
                new AdvertisingOptions.Builder().setStrategy(STRATEGY).build())
                .addOnSuccessListener(unused -> {
                    if (session != next) return;
                    client.startDiscovery(SERVICE_ID, next.discovery,
                            new DiscoveryOptions.Builder().setStrategy(STRATEGY).build())
                            .addOnSuccessListener(ignored -> {
                                if (session != next) return;
                                next.ready = true;
                                listener.onRadioChanged();
                            })
                            .addOnFailureListener(error -> startFailed(next, "finding nearby phones", error));
                })
                .addOnFailureListener(error -> startFailed(next, "making this phone discoverable", error));
    }

    private void startFailed(Session failed, String stage, Exception error) {
        if (session != failed) return;
        tuneOut();
        if (error instanceof ApiException apiError) {
            int code = apiError.getStatusCode();
            listener.onStatus("Couldn’t tune in while " + stage + ".\n"
                    + ConnectionsStatusCodes.getStatusCodeString(code) + " (" + code + ")");
        } else {
            listener.onStatus("Couldn’t tune in while " + stage + ".\n"
                    + error.getClass().getSimpleName());
        }
    }

    void tuneOut() {
        if (session == null) return;
        session = null;
        client.stopDiscovery();
        client.stopAdvertising();
        client.stopAllEndpoints();
        listener.onRadioChanged();
    }

    void send(byte[] audio) {
        Session current = session;
        if (current == null || current.connected.isEmpty()) {
            listener.onStatus("Nobody nearby to receive that clip.");
            return;
        }
        List<String> recipients = new ArrayList<>(current.connected.keySet());
        client.sendPayload(recipients, Payload.fromBytes(audio))
                .addOnSuccessListener(unused -> {
                    if (session == current) listener.onStatus("Broadcast queued.");
                })
                .addOnFailureListener(error -> {
                    if (session == current) listener.onStatus("Broadcast failed. Try again.");
                });
    }

    private final class Session {
        private final String nickname = "Driver " + UUID.randomUUID().toString().substring(0, 8);
        private final Map<String, String> pending = new HashMap<>();
        private final Map<String, String> connected = new HashMap<>();
        private boolean ready;

        private final EndpointDiscoveryCallback discovery = new EndpointDiscoveryCallback() {
            @Override public void onEndpointFound(String id, DiscoveredEndpointInfo info) {
                // A deterministic initiator avoids simultaneous requests from both phones.
                if (session != Session.this || !validName(info.getEndpointName())
                        || nickname.compareTo(info.getEndpointName()) >= 0
                        || pending.containsKey(id) || connected.containsKey(id)) return;
                pending.put(id, info.getEndpointName());
                client.requestConnection(nickname, id, connections)
                        .addOnFailureListener(error -> pending.remove(id));
            }

            @Override public void onEndpointLost(String id) {}
        };

        private final ConnectionLifecycleCallback connections = new ConnectionLifecycleCallback() {
            @Override public void onConnectionInitiated(String id, ConnectionInfo info) {
                if (session != Session.this || !validName(info.getEndpointName())) {
                    client.rejectConnection(id);
                    return;
                }
                pending.put(id, info.getEndpointName());
                client.acceptConnection(id, payloads)
                        .addOnFailureListener(error -> pending.remove(id));
            }

            @Override public void onConnectionResult(String id, ConnectionResolution result) {
                if (session != Session.this) return;
                String name = pending.remove(id);
                if (result.getStatus().isSuccess() && name != null) {
                    connected.put(id, name);
                    listener.onRadioChanged();
                }
            }

            @Override public void onDisconnected(String id) {
                if (session != Session.this) return;
                pending.remove(id);
                connected.remove(id);
                listener.onRadioChanged();
            }
        };

        private final PayloadCallback payloads = new PayloadCallback() {
            @Override public void onPayloadReceived(String id, Payload payload) {
                if (session != Session.this || !connected.containsKey(id)
                        || payload.getType() != Payload.Type.BYTES) return;
                byte[] audio = payload.asBytes();
                if (audio != null && audio.length > 8 && audio.length <= MAX_CLIP_BYTES
                        && audio[4] == 'f' && audio[5] == 't'
                        && audio[6] == 'y' && audio[7] == 'p') {
                    listener.onClip(connected.get(id), audio);
                }
            }

            @Override public void onPayloadTransferUpdate(String id, PayloadTransferUpdate update) {}
        };
    }

    private static boolean validName(String name) {
        return name != null && name.matches("Driver [a-f0-9]{8}");
    }
}
