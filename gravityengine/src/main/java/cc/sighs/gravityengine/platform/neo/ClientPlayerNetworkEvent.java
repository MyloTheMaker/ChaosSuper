package cc.sighs.gravityengine.platform.neo;

public final class ClientPlayerNetworkEvent {
    private ClientPlayerNetworkEvent() {}
    public record LoggingIn() {}
    public record LoggingOut() {}
}
