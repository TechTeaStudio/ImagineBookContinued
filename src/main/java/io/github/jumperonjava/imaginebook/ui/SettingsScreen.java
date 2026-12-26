package io.github.jumperonjava.imaginebook.ui;

import io.github.jumperonjava.imaginebook.Config;
import io.github.jumperonjava.imaginebook.image.StatusText;
import io.github.jumperonjava.imaginebook.resolvers.DownloadError;
import io.github.jumperonjava.imaginebook.resolvers.HttpFetcher;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Mode;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;
import io.github.jumperonjava.imaginebook.resolvers.SystemProxy;
import io.github.jumperonjava.imaginebook.resolvers.UrlResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * The mod's settings, opened from Mod Menu: how pictures are downloaded (proxy, time limits, attempts)
 * and how they are written into a book. Nothing changes until "Done"; the connection check tries the
 * values on the screen, saved or not.
 */
public final class SettingsScreen extends Screen {
    /** Always there and tiny; what Imgur shows for a deleted picture. */
    private static final URI CHECKED = URI.create("https://i.imgur.com/removed.png");
    private static final int COLUMN = 152, GAP = 6, WIDTH = 2 * COLUMN + GAP, ROW = 20, STEP = 22, ROWS = 8;
    private static final int MUTED = 0xFFB0B0B0, GOOD = 0xFF7FE08A, BAD = 0xFFFF9C82;

    private final Screen parent;
    private final Config.Data draft;
    private EditBox host;
    private EditBox port;
    private Button done;
    private Button check;
    private int top;
    private int ticks;
    private Optional<Route> system = Optional.empty();
    private Component result = Component.empty();
    private int resultColor = MUTED;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("imaginebook.settings.title"));
        this.parent = parent;
        this.draft = new Config.Data();
        copy(Config.INSTANCE.data(), draft);
    }

    /** The settings this screen edits; the rest of the file stays as it is. */
    private static void copy(Config.Data from, Config.Data to) {
        to.proxyMode = from.proxyMode;
        to.proxyHost = from.proxyHost;
        to.proxyPort = from.proxyPort;
        to.connectTimeoutSeconds = from.connectTimeoutSeconds;
        to.readTimeoutSeconds = from.readTimeoutSeconds;
        to.retryAttempts = from.retryAttempts;
        to.retryDelaySeconds = from.retryDelaySeconds;
        to.maxConcurrentDownloads = from.maxConcurrentDownloads;
        to.maxDownloadBytes = from.maxDownloadBytes;
        to.compatLinks = from.compatLinks;
        to.hideLinks = from.hideLinks;
        to.moveControls = from.moveControls;
    }

    @Override
    protected void init() {
        int left = (width - WIDTH) / 2, right = left + COLUMN + GAP;
        // The rows of controls, two lines for the check's answer and the closing buttons; 240 is the lowest screen.
        top = Math.max(16, (height - (ROWS * STEP + 22 + ROW)) / 2);
        int y = top;
        addRenderableWidget(CycleButton.builder(SettingsScreen::modeName, draft.proxyMode).withValues(Mode.values())
                .withTooltip(mode -> Tooltip.create(Component.translatable("imaginebook.settings.proxy." + key(mode) + ".tooltip")))
                .create(left, y, WIDTH, ROW, Component.translatable("imaginebook.settings.proxy"), (button, mode) -> {
                    draft.proxyMode = mode;
                    refresh();
                }));
        y += STEP;
        host = addRenderableWidget(new EditBox(font, left, y, WIDTH - 66, ROW, Component.translatable("imaginebook.settings.host")));
        host.setMaxLength(255);
        host.setHint(Component.literal("127.0.0.1").withStyle(ChatFormatting.DARK_GRAY));
        host.setValue(draft.proxyHost);
        host.setResponder(value -> {
            draft.proxyHost = value.strip();
            refresh();
        });
        port = addRenderableWidget(new EditBox(font, left + WIDTH - 60, y, 60, ROW, Component.translatable("imaginebook.settings.port")));
        port.setMaxLength(5);
        port.setHint(Component.literal("8080").withStyle(ChatFormatting.DARK_GRAY));
        port.setValue(draft.proxyPort > 0 ? String.valueOf(draft.proxyPort) : "");
        port.setResponder(value -> {
            draft.proxyPort = value.matches("\\d{1,5}") ? Integer.parseInt(value) : 0;
            refresh();
        });
        y += STEP;
        number(left, y, "connect_timeout", SettingsScreen::seconds, draft.connectTimeoutSeconds, v -> draft.connectTimeoutSeconds = v, 3, 5, 10, 15, 20, 30, 60);
        number(right, y, "read_timeout", SettingsScreen::seconds, draft.readTimeoutSeconds, v -> draft.readTimeoutSeconds = v, 5, 10, 15, 20, 30, 60);
        y += STEP;
        number(left, y, "attempts", v -> Component.literal(String.valueOf(v)), draft.retryAttempts, v -> draft.retryAttempts = v, 1, 2, 3, 5, 8, 10);
        number(right, y, "delay", SettingsScreen::seconds, draft.retryDelaySeconds, v -> draft.retryDelaySeconds = v, 1, 2, 3, 5, 10, 30);
        y += STEP;
        number(left, y, "parallel", v -> Component.literal(String.valueOf(v)), draft.maxConcurrentDownloads, v -> draft.maxConcurrentDownloads = v, 1, 2, 3, 4, 6, 8);
        number(right, y, "size", v -> Component.translatable("imaginebook.settings.megabytes", v),
                (int) Math.max(1, draft.maxDownloadBytes / (1024 * 1024)), v -> draft.maxDownloadBytes = v * 1024L * 1024L, 2, 4, 8, 16, 32, 64);
        y += STEP;
        addRenderableWidget(CycleButton.onOffBuilder(draft.compatLinks)
                .withTooltip(on -> ControlButton.tooltip("imaginebook.gui.compat.tooltip"))
                .create(left, y, COLUMN, ROW, Component.translatable("imaginebook.settings.compat"), (button, on) -> draft.compatLinks = on));
        addRenderableWidget(CycleButton.onOffBuilder(draft.hideLinks)
                .withTooltip(on -> ControlButton.tooltip("imaginebook.gui.hide.tooltip"))
                .create(right, y, COLUMN, ROW, Component.translatable("imaginebook.settings.hide"), (button, on) -> draft.hideLinks = on));
        y += STEP;
        addRenderableWidget(CycleButton.builder(SettingsScreen::controlsPlace, draft.moveControls).withValues(true, false)
                .withTooltip(move -> ControlButton.tooltip("imaginebook.settings.controls." + place(move) + ".tooltip"))
                .create(left, y, WIDTH, ROW, Component.translatable("imaginebook.settings.controls"), (button, move) -> draft.moveControls = move));
        y += STEP;
        check = addRenderableWidget(Button.builder(Component.translatable("imaginebook.settings.check"), button -> check())
                .bounds(left, y, WIDTH, ROW).tooltip(ControlButton.tooltip("imaginebook.settings.check.tooltip")).build());
        y += STEP + 22;
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> save()).bounds(left, y, COLUMN, ROW).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(right, y, COLUMN, ROW).build());
        system = SystemProxy.find(CHECKED);
        refresh();
    }

    private void number(int x, int y, String name, IntFunction<Component> label, int value, Consumer<Integer> change, Integer... choices) {
        var values = new TreeSet<>(List.of(choices));
        values.add(value);                                  // a number written into the file by hand stays selectable
        addRenderableWidget(CycleButton.<Integer>builder(label::apply, value).withValues(List.copyOf(values))
                .withTooltip(v -> ControlButton.tooltip("imaginebook.settings." + name + ".tooltip"))
                .create(x, y, COLUMN, ROW, Component.translatable("imaginebook.settings." + name), (button, v) -> change.accept(v)));
    }

    private static Component seconds(int value) {
        return Component.translatable("imaginebook.settings.seconds", value);
    }

    private static String key(Mode mode) {
        return mode.name().toLowerCase(Locale.ROOT);
    }

    private static Component modeName(Mode mode) {
        return Component.translatable("imaginebook.settings.proxy." + key(mode));
    }

    private static String place(boolean move) {
        return move ? "aside" : "vanilla";
    }

    private static Component controlsPlace(boolean move) {
        return Component.translatable("imaginebook.settings.controls." + place(move));
    }

    private boolean ownProxy() {
        return draft.proxyMode == Mode.HTTP || draft.proxyMode == Mode.SOCKS;
    }

    private void refresh() {
        if (done == null) return;                            // a field's responder during init
        host.setVisible(ownProxy());
        port.setVisible(ownProxy());
        boolean valid = !ownProxy() || NetworkRoutes.validProxy(draft.proxyHost, draft.proxyPort);
        done.active = valid;
        check.active = valid;
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) system = SystemProxy.find(CHECKED);     // a VPN client may be switched on meanwhile
    }

    private void check() {
        check.active = false;
        show(Component.translatable("imaginebook.settings.checking"), MUTED);
        var settings = draft.network();
        Thread worker = new Thread(() -> {
            Component answer;
            int color;
            try {
                var probe = new HttpFetcher(() -> settings, SystemProxy::find).probe(CHECKED);
                answer = probe.route().direct() ? Component.translatable("imaginebook.settings.works.direct", probe.millis())
                        : Component.translatable("imaginebook.settings.works.proxy", probe.route().address(), probe.millis());
                color = GOOD;
            } catch (IOException | RuntimeException e) {
                answer = reasons(DownloadError.of(e, Route.DIRECT));
                color = BAD;
            }
            Component shown = answer;
            int shade = color;
            screenExecutor.execute(() -> {
                show(shown, shade);
                refresh();
            });
        }, "ImagineBook connection check");
        worker.setDaemon(true);
        worker.start();
    }

    private static Component reasons(DownloadError error) {
        MutableComponent text = Component.empty();
        for (StatusText.Line line : StatusText.reasons(error)) {
            if (!text.getSiblings().isEmpty()) text.append(" ");
            text.append(Component.translatable(line.key(), line.args()));
        }
        return text;
    }

    private void show(Component text, int color) {
        result = text;
        resultColor = color;
    }

    private void save() {
        Config.INSTANCE.mutateData(data -> {
            copy(draft, data);
            return data;
        });
        UrlResolver.DOWNLOADER.applySettings();
        onClose();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, top - 13, 0xFFFFFFFF);
        if (!ownProxy()) {
            Component now = draft.proxyMode == Mode.DIRECT ? Component.translatable("imaginebook.settings.now.direct")
                    : system.map(route -> Component.translatable("imaginebook.settings.now.system", route.address()))
                            .orElseGet(() -> Component.translatable("imaginebook.settings.now.none"));
            context.centeredText(font, now, width / 2, top + STEP + 6, MUTED);
        }
        int y = top + ROWS * STEP;
        for (var line : font.split(result, WIDTH).stream().limit(2).toList()) {
            context.centeredText(font, line, width / 2, y, resultColor);
            y += font.lineHeight + 1;
        }
    }
}
