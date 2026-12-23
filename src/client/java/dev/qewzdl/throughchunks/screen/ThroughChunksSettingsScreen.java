package dev.qewzdl.throughchunks.screen;

import dev.qewzdl.throughchunks.config.ClientConfig;
import dev.qewzdl.throughchunks.config.ConfigFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

public final class ThroughChunksSettingsScreen extends OptionsSubScreen {
    private final Consumer<ClientConfig> apply;
    private ClientConfig draft;

    public ThroughChunksSettingsScreen(ClientConfig draft, Consumer<ClientConfig> apply) {
        super(null, Minecraft.getInstance().options, label("title"));
        this.draft = draft;
        this.apply = apply;
    }

    private static Component label(String name) {
        return Component.translatable("throughchunks.settings." + name);
    }

    @Override
    protected void addOptions() {
        list.addHeader(label("hud"));
        toggle("showHud", draft.showHud());
        toggle("showCoordinates", draft.showCoordinates());
        toggle("showPlayerY", draft.showPlayerY());
        toggle("showTimer", draft.showTimer());
        toggle("showRandom", draft.showRandom());
        toggle("showTotal", draft.showTotal());
        toggle("showCooldown", draft.showCooldown());
        toggle("showHints", draft.showHints());
        toggle("showVoting", draft.showVoting());
        toggle("showBackground", draft.showBackground());
        list.addHeader(label("appearance"));
        cycle("position", draft.position(), List.of("topLeft", "topRight", "bottomLeft", "bottomRight"));
        slider("scale", draft.scale(), 50, 200, 100);
        slider("opacity", draft.opacity(), 0, 100, 100);
        slider("offsetX", draft.offsetX(), 0, 500, 1);
        slider("offsetY", draft.offsetY(), 0, 500, 1);
        list.addHeader(label("border"));
        toggle("showChunkBorder", draft.showChunkBorder());
        toggle("animateBorder", draft.animateBorder());
        toggle("transitions", draft.transitions());
        slider("borderOpacity", draft.borderOpacity(), 0, 100, 100);
        cycle("borderColor", draft.borderColor(), List.of("#55D9FF", "#FFFFFF", "#75FF92", "#FFBA55",
                "#FF667F", "#B388FF", "#3388FF"));
        list.addHeader(label("audio"));
        toggle("teleportSound", draft.teleportSound());
        toggle("voteSound", draft.voteSound());
    }

    private void toggle(String name, boolean value) {
        list.addBig(Button.builder(CommonComponents.optionStatus(label(name), value), button -> {
            boolean next = !ConfigFile.properties(draft).get(name).getAsBoolean();
            draft = draft.with(name, next);
            button.setMessage(CommonComponents.optionStatus(label(name), next));
        }).build());
    }

    private Component choice(String name, String value) {
        var text = value.startsWith("#") ? Component.literal(value)
                .withColor(Integer.parseInt(value.substring(1), 16)) : label(value);
        return CommonComponents.optionNameValue(label(name), text);
    }

    private void cycle(String name, String current, List<String> values) {
        list.addBig(Button.builder(choice(name, current), button -> {
            var old = ConfigFile.properties(draft).get(name).getAsString();
            String next = values.get((values.indexOf(old) + 1) % values.size());
            draft = draft.with(name, next);
            button.setMessage(choice(name, next));
        }).build());
    }

    private void slider(String name, double current, int min, int max, int factor) {
        list.addBig(new AbstractSliderButton(0, 0, 310, 20, Component.empty(), (current * factor - min) / (max - min)) {
            { updateMessage(); }

            private int amount() { return min + (int) Math.round(value * (max - min)); }

            @Override
            protected void updateMessage() {
                setMessage(Component.translatable("throughchunks.settings." + name, amount()));
            }

            @Override
            protected void applyValue() {
                if (factor == 1) draft = draft.with(name, amount());
                else draft = draft.with(name, (double) amount() / factor);
            }
        });
    }

    @Override
    protected void addFooter() {
        var row = layout.addToFooter(LinearLayout.horizontal().spacing(4));
        row.addChild(Button.builder(CommonComponents.GUI_DONE, button -> {
            try {
                ConfigFile.save("throughchunks-client", draft);
                apply.accept(draft);
                onClose();
            } catch (IOException | SecurityException error) {
                LoggerFactory.getLogger("throughchunks").error("Cannot save client settings", error);
                button.setMessage(Component.translatable("throughchunks.config.failed"));
            }
        }).width(66).build());
        row.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).width(70).build());
        row.addChild(Button.builder(label("reset"), button ->
                minecraft.gui.setScreen(new ThroughChunksSettingsScreen(ClientConfig.DEFAULT, apply))).width(76).build());
        row.addChild(Button.builder(label("preview"), button ->
                minecraft.gui.setScreen(new Preview(draft, apply))).width(86).build());
    }

    public static final class Preview extends Screen {
        public final ClientConfig settings;
        private final Consumer<ClientConfig> apply;

        Preview(ClientConfig settings, Consumer<ClientConfig> apply) {
            super(label("preview"));
            this.settings = settings;
            this.apply = apply;
        }

        @Override
        protected void init() {
            addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                    .bounds(width / 2 - 50, height - 26, 100, 20).build());
        }

        @Override
        public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {}

        @Override
        public void onClose() {
            minecraft.gui.setScreen(new ThroughChunksSettingsScreen(settings, apply));
        }
    }
}
