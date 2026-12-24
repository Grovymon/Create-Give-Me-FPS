package dev.creategmf.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.creategmf.config.CreateParticleMode;
import dev.creategmf.config.DeveloperLogLevel;
import dev.creategmf.config.DistantAnimationMode;
import dev.creategmf.config.FlywheelBackendMode;
import dev.creategmf.config.GmfConfig;
import dev.creategmf.config.MechanismAnimationGroup;
import dev.creategmf.config.PcProfile;
import dev.creategmf.client.RendererRestartTracker;
import dev.creategmf.diagnostics.DeveloperDiagnostics;
import dev.creategmf.integration.FlywheelBackendController;
import dev.creategmf.integration.ModCompatibilityDetector;
import dev.creategmf.integration.ShaderStatusDetector;
import dev.creategmf.optimization.animations.DistantAnimationController;
import dev.creategmf.optimization.occlusion.CreateOcclusionController;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * The settings screen intentionally uses lightweight hand-drawn controls instead
 * of a grid of vanilla buttons.  Every control still writes the normal GMF config.
 */
public final class GmfSettingsScreen extends GmfScreen {
    // A full 0–256 slider is too sensitive in a normal-sized Minecraft GUI:
    // moving the mouse by one pixel can change several blocks.  Full detail
    // beyond two chunks is also deliberately not part of this optimisation
    // control, so make the useful range precise and predictable.
    private static final int MAX_ANIMATION_DISTANCE = 32;
    private static final int[] REDUCED_ANIMATION_FPS = {1, 2, 5, 10, 15, 20, 30};
    private static final int[] ANIMATION_UPDATE_TICKS = {1, 2, 3, 4, 5};
    private static final String FEEDBACK_URL = "https://github.com/Grovymon/Create-Give-Me-FPS/issues";
    private static final ResourceLocation MOD_ICON = ResourceLocation.fromNamespaceAndPath("create_gmf", "textures/gui/logo.png");

    private final List<HitArea> hitAreas = new ArrayList<>();
    private final List<TooltipArea> tooltipAreas = new ArrayList<>();
    private Page page = Page.MECHANISMS;
    private EditBox searchBox;
    private EditBox animationDistanceInput;
    private boolean syncingAnimationDistanceInput;
    private String search = "";
    private int panelLeft;
    private int panelRight;
    private int contentLeft;
    private int contentRight;
    private boolean individualMechanismsOpen;
    private int scrollOffset;
    private int maxScroll;
    private int drawnContentBottom;
    private boolean drawingScrollableContent;
    private boolean draggingAnimationDistance;
    private boolean updatingAnimationDistanceFromSlider;
    private boolean animationDistanceChangedDuringDrag;
    private int animationSliderLeft;
    private int animationSliderRight;
    private int animationSliderTop;
    private int animationSliderBottom;
    private java.util.function.IntConsumer animationSliderSetter;

    public GmfSettingsScreen(Screen parent) {
        super(Component.translatable("gui.create_gmf.rendering_settings"), parent);
    }

    @Override
    protected void init() {
        rebuildSearchBox();
    }

    private void rebuildSearchBox() {
        setFocused(null);
        if (searchBox != null) {
            removeWidget(searchBox);
            searchBox = null;
        }
        if (animationDistanceInput != null) {
            removeWidget(animationDistanceInput);
            animationDistanceInput = null;
        }
        if (page == Page.MECHANISMS && !individualMechanismsOpen) {
            animationDistanceInput = new EditBox(font, 0, 0, 1, 18,
                    Component.translatable("config.create_gmf.animation_distance_slider"));
            animationDistanceInput.setMaxLength(2);
            animationDistanceInput.setFilter(value -> value.isEmpty() || value.matches("\\d{1,2}"));
            animationDistanceInput.setBordered(false);
            // Register for input only: sliderRow draws one centred copy of the value.
            animationDistanceInput.setValue(Integer.toString(GmfConfig.CLIENT.distantAnimationDistance.get().intValue()));
            animationDistanceInput.setResponder(this::applyAnimationDistanceText);
            addWidget(animationDistanceInput);
        }
        if (page != Page.MECHANISMS || !individualMechanismsOpen) {
            return;
        }
        searchBox = new EditBox(font, 0, 0, 1, 18, Component.translatable("gui.create_gmf.settings.search"));
        searchBox.setHint(Component.translatable("gui.create_gmf.settings.search_hint"));
        searchBox.setValue(search);
        searchBox.setResponder(value -> search = value);
        addRenderableWidget(searchBox);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawShell(graphics);
        hitAreas.clear();
        tooltipAreas.clear();
        animationSliderSetter = null;
        drawTopBar(graphics, mouseX, mouseY);
        drawNavigation(graphics, mouseX, mouseY);
        beginContent();
        int viewportBottom = contentViewportBottom();
        drawnContentBottom = VIEW_TOP;
        drawingScrollableContent = true;
        graphics.enableScissor(contentLeft, VIEW_TOP, contentRight, viewportBottom);
        graphics.pose().pushPose();
        graphics.pose().translate(0, -scrollOffset, 0);
        cardStart = drawPageHeading(graphics);
        int scrolledMouseY = mouseY + scrollOffset;
        switch (page) {
            case MECHANISMS -> {
                if (individualMechanismsOpen) drawIndividualMechanisms(graphics, mouseX, scrolledMouseY);
                else drawMechanisms(graphics, mouseX, scrolledMouseY);
            }
            case PARTICLES -> drawParticles(graphics, mouseX, scrolledMouseY);
            case FLYWHEEL -> drawFlywheel(graphics, mouseX, scrolledMouseY);
            case SHADERS -> drawShaders(graphics, mouseX, scrolledMouseY);
            case OTHER -> drawOther(graphics, mouseX, scrolledMouseY);
            case FEEDBACK -> drawFeedback(graphics, mouseX, scrolledMouseY);
        }
        graphics.pose().popPose();
        graphics.disableScissor();
        drawingScrollableContent = false;
        maxScroll = Math.max(0, drawnContentBottom - viewportBottom);
        scrollOffset = Math.clamp(scrollOffset, 0, maxScroll);
        drawScrollbar(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        drawTooltips(graphics, mouseX, mouseY);
    }

    private static final int VIEW_TOP = 53;
    private int cardStart;
    private long nextSample;
    private dev.creategmf.profiler.FrameStatistics stats = dev.creategmf.profiler.FrameStatistics.EMPTY;
    private final String version = net.neoforged.fml.ModList.get().getModContainerById("create_gmf")
            .map(mod -> mod.getModInfo().getVersion().toString()).orElse("");

    private void drawShell(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xDB211D1B, 0xEC101116);
        panelLeft = Math.max(5, (width - 900) / 2);
        panelRight = width - panelLeft;
        surface(g, panelLeft, 5, panelRight - panelLeft, height - 10, 0xFF37343C, 0xFF17191F);
        g.fill(panelLeft + 2, 7, panelRight - 2, 46, 0xFF202229);
        g.fill(panelLeft + 2, 46, panelRight - 2, 47, 0xFF35373E);
        g.fill(panelLeft + 1, 47, panelLeft + sidebarWidth(), height - 37, 0xFF1B1D24);
        g.fill(panelLeft + 2, height - 37, panelRight - 2, height - 7, 0xFF202229);
    }

    private void drawTopBar(GuiGraphics g, int mx, int my) {
        g.blit(MOD_ICON, panelLeft + 8, 12, 28, 28, 0, 0, 64, 64, 64, 64);
        int right = panelRight - 9;
        int profileX = right - 207;
        Component label = Component.translatable("gui.create_gmf.profile_label");
        int labelX = profileX - 7 - font.width(label);
        boolean wide = labelX > panelLeft + 160;
        if (wide) g.drawString(font, label, labelX, 22, 0xFFA0A4AD, false);
        int room = (wide ? labelX : profileX) - panelLeft - 46;
        g.drawString(font, room >= font.width("Create: Give Me FPS") ? "Create: Give Me FPS" : "GMF",
                panelLeft + 41, 15, 0xFFF5F2EB, false);
        if (room >= font.width(version)) g.drawString(font, version, panelLeft + 41, 28, 0xFFA1A7B3, false);
        drawDropdownValue(g, profileX, 12, 131, Component.translatable(GmfConfig.CLIENT.pcProfile.get().translationKey()),
                false, mx, my);
        addHitArea(profileX, 12, 131, 28, () -> minecraft.setScreen(new GmfProfileSelectionScreen(this)));
        drawAction(g, right - 70, 12, 70, Component.translatable("gui.create_gmf.reset_short"), false, mx, my);
        addHitArea(right - 70, 12, 70, 28, this::reset);
        int bottom = height - 32;
        boolean restart = RendererRestartTracker.isRestartRequired();
        Component hint = Component.translatable(restart ? "gui.create_gmf.restart_short" : "gui.create_gmf.profile_dialog_hint");
        g.drawString(font, trim(hint, right - panelLeft - 92), panelLeft + 10, bottom + 7,
                restart ? 0xFFFF7777 : 0xFFA1A7B3, false);
        boolean hover = contains(right - 72, bottom, 72, 21, mx, my);
        surface(g, right - 72, bottom, 72, 21, 0xFFEDB86A, hover ? 0xFFFFD798 : 0xFFD6A461);
        Component done = Component.translatable("gui.done");
        g.drawString(font, done, right - 36 - font.width(done) / 2, bottom + 7, 0xFF20170D, false);
        addHitArea(right - 72, bottom, 72, 21, this::onClose);
    }

    private void drawNavigation(GuiGraphics g, int mx, int my) {
        int x = panelLeft + 5, w = sidebarWidth() - 10;
        int y = VIEW_TOP;
        if (height >= 290) {
            g.drawString(font, Component.translatable("gui.create_gmf.sections"), x + 7, y + 4, 0xFF999FAE, false);
            y += 20;
        }
        int step = Math.min(34, (contentViewportBottom() - y) / Page.values().length);
        for (Page option : Page.values()) {
            boolean selected = option == page;
            boolean hover = contains(x, y, w, step - 3, mx, my);
            if (selected || hover) surface(g, x, y, w, step - 3, selected ? 0xFF765B36 : 0xFF3C404B,
                    selected ? 0xFF3A2F21 : 0xFF292C35);
            int color = selected ? 0xFFF4C888 : 0xFFB5BAC5;
            int baseline = y + (step - 11) / 2;
            g.drawString(font, option.symbol, x + 5, baseline, color, false);
            g.drawString(font, trim(Component.translatable(option.key), w - 20), x + 16, baseline, color, false);
            addHitArea(x, y, w, step - 3, () -> switchPage(option));
            y += step;
        }
    }

    private int drawPageHeading(GuiGraphics g) {
        int w = contentRight - contentLeft;
        g.drawString(font, Component.translatable(page.key), contentLeft, VIEW_TOP + 2, 0xFFF5F2EB, false);
        int y = drawWrappedText(g, Component.translatable(page.key + ".hint"), contentLeft,
                VIEW_TOP + 15, w, 0xFFA2A7B3) + 6;
        if (page != Page.MECHANISMS || individualMechanismsOpen) return y;
        long now = Util.getMillis();
        if (now >= nextSample) {
            stats = dev.creategmf.profiler.FrameTimeCollector.INSTANCE.menuSnapshot();
            nextSample = now + 1000;
        }
        int cell = (w - 8) / 3;
        metric(g, contentLeft, y, cell, "FPS", stats.averageFps());
        metric(g, contentLeft + cell + 4, y, cell, "1% Low", stats.onePercentLow());
        metric(g, contentLeft + 2 * cell + 8, y, cell, Component.translatable("gui.create_gmf.frame_ms").getString(),
                stats.averageMilliseconds());
        return y + 38;
    }

    private void metric(GuiGraphics g, int x, int y, int w, String label, double value) {
        surface(g, x, y, w, 32, 0xFF343843, 0xFF22252D);
        g.drawString(font, label, x + 5, y + 5, 0xFFA2A7B3, false);
        g.drawString(font, value > 0 ? Double.toString(Math.round(value * 10) / 10.0) : "—",
                x + 5, y + 18, 0xFFF2C07C, false);
    }

    private void drawMechanisms(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int cardWidth = contentRight - contentLeft;
        int left = contentLeft;
        int y = cardStart;
        int cardTop = y;
        y = beginCard(graphics, left, y, cardWidth, Component.translatable("gui.create_gmf.card.general"));
        y = toggleRow(graphics, left, y, cardWidth, Component.translatable("gui.create_gmf.all_mechanisms"),
                allMechanismsEnabled(), this::toggleAllMechanisms, mouseX, mouseY);
        y = toggleRow(graphics, left, y, cardWidth,
                Component.translatable("config.create_gmf.occlusion_culling"),
                GmfConfig.CLIENT.createOcclusionCulling.get(), () -> {
                    GmfConfig.CLIENT.createOcclusionCulling.set(!GmfConfig.CLIENT.createOcclusionCulling.get());
                    customAndSave();
                    CreateOcclusionController.onConfigurationChanged();
                }, mouseX, mouseY);
        addTooltipArea(left, y - 29, cardWidth - 64, 22,
                Component.translatable("tooltip.create_gmf.occlusion_culling"));
        y = sliderRow(graphics, left, y, cardWidth, Component.translatable("config.create_gmf.animation_distance_slider"),
                GmfConfig.CLIENT.distantAnimationDistance.get().intValue(), 0, MAX_ANIMATION_DISTANCE,
                this::setAnimationDistance, Component.translatable("tooltip.create_gmf.animation_distance"), mouseX, mouseY);
        y = cycleRow(graphics, left, y, cardWidth, Component.translatable("gui.create_gmf.distant_animation_mode"),
                Component.translatable(GmfConfig.CLIENT.distantAnimationMode.get().translationKey()), () -> {
                    GmfConfig.CLIENT.distantAnimationMode.set(next(DistantAnimationMode.values(),
                            GmfConfig.CLIENT.distantAnimationMode.get()));
                    customAndRefresh();
                }, () -> {
                    GmfConfig.CLIENT.distantAnimationMode.set(previous(DistantAnimationMode.values(),
                            GmfConfig.CLIENT.distantAnimationMode.get()));
                    customAndRefresh();
                }, Component.translatable("tooltip.create_gmf.distant_animation_mode"), mouseX, mouseY);
        y = cycleRow(graphics, left, y, cardWidth, Component.translatable("config.create_gmf.reduced_animation_fps"),
                Component.translatable("unit.create_gmf.fps", GmfConfig.CLIENT.reducedAnimationFps.get()), () -> {
                    GmfConfig.CLIENT.reducedAnimationFps.set(next(REDUCED_ANIMATION_FPS,
                            GmfConfig.CLIENT.reducedAnimationFps.get()));
                    customAndRefresh();
                }, () -> {
                    GmfConfig.CLIENT.reducedAnimationFps.set(previous(REDUCED_ANIMATION_FPS,
                            GmfConfig.CLIENT.reducedAnimationFps.get()));
                    customAndRefresh();
                }, Component.translatable("tooltip.create_gmf.reduced_animation_fps"), mouseX, mouseY);
        y = cycleRow(graphics, left, y, cardWidth, Component.translatable("config.create_gmf.animation_update_ticks"),
                Component.translatable("unit.create_gmf.ticks", GmfConfig.CLIENT.animationUpdateTickDivisor.get()), () -> {
                    GmfConfig.CLIENT.animationUpdateTickDivisor.set(next(ANIMATION_UPDATE_TICKS,
                            GmfConfig.CLIENT.animationUpdateTickDivisor.get()));
                    customAndSave();
                }, () -> {
                    GmfConfig.CLIENT.animationUpdateTickDivisor.set(previous(ANIMATION_UPDATE_TICKS,
                            GmfConfig.CLIENT.animationUpdateTickDivisor.get()));
                    customAndSave();
                }, Component.translatable("tooltip.create_gmf.animation_update_ticks"), mouseX, mouseY);
        endCard(graphics, left, cardTop, cardWidth, y);

        y += 12;
        cardTop = y;
        y = beginCard(graphics, left, y, cardWidth, Component.translatable("gui.create_gmf.card.animations"));
        drawAction(graphics, left + 12, y, Math.min(230, cardWidth - 24),
                Component.translatable("gui.create_gmf.open_individual_mechanisms"), false, mouseX, mouseY);
        addHitArea(left + 12, y, Math.min(230, cardWidth - 24), 28, () -> {
            individualMechanismsOpen = true;
            scrollOffset = 0;
            rebuildSearchBox();
        });
        y += 36;
        endCard(graphics, left, cardTop, cardWidth, y);

        y += 12;
        cardTop = y;
        y = beginCard(graphics, left, y, cardWidth, Component.translatable("gui.create_gmf.card.belts"));
        y = toggleRow(graphics, left, y, cardWidth,
                Component.translatable("config.create_gmf.render_transported_belt_items"),
                GmfConfig.CLIENT.renderTransportedBeltItems.get(), () -> {
                    GmfConfig.CLIENT.renderTransportedBeltItems.set(!GmfConfig.CLIENT.renderTransportedBeltItems.get());
                    customAndRefresh();
                }, mouseX, mouseY);
        y = toggleRow(graphics, left, y, cardWidth, Component.translatable("config.create_gmf.belt_item_shadows"),
                GmfConfig.CLIENT.beltItemShadowOptimization.get(), () -> {
                    GmfConfig.CLIENT.beltItemShadowOptimization.set(!GmfConfig.CLIENT.beltItemShadowOptimization.get());
                    customAndSave();
                }, mouseX, mouseY);
        y += 8;
        y = toggleRow(graphics, left, y, cardWidth,
                Component.translatable("config.create_gmf.crushing_output_rendering"),
                GmfConfig.CLIENT.crushingOutputRendering.get(), () -> {
                    GmfConfig.CLIENT.crushingOutputRendering.set(!GmfConfig.CLIENT.crushingOutputRendering.get());
                    customAndSave();
                }, mouseX, mouseY);
        addTooltipArea(left, y - 29, cardWidth - 64, 22,
                Component.translatable("gui.create_gmf.settings.crushing_hint"));
        endCard(graphics, left, cardTop, cardWidth, y);

    }

    private void drawIndividualMechanisms(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int width = contentRight - contentLeft;
        int y = cardStart;
        int top = y;
        y = beginCard(graphics, contentLeft, y, width, Component.translatable("gui.create_gmf.card.mechanism_list"));
        drawAction(graphics, contentLeft + 12, y, 110, Component.translatable("gui.create_gmf.back"), false, mouseX, mouseY);
        addHitArea(contentLeft + 12, y, 110, 28, () -> {
            individualMechanismsOpen = false;
            scrollOffset = 0;
            rebuildSearchBox();
        });
        y += 36;
        if (searchBox != null) {
            searchBox.setX(contentLeft + 12);
            searchBox.setY(y - scrollOffset);
            searchBox.setWidth(width - 24);
            searchBox.setHeight(18);
            searchBox.visible = searchBox.getY() >= VIEW_TOP && searchBox.getY() + 18 <= contentViewportBottom();
            y += 28;
        }
        int found = 0;
        for (MechanismAnimationGroup group : MechanismAnimationGroup.values()) {
            if (!matches(group)) continue;
            y = toggleRow(graphics, contentLeft, y, width, Component.translatable(group.translationKey()),
                    GmfConfig.CLIENT.mechanismAnimations.get(group).get(), () -> {
                        var value = GmfConfig.CLIENT.mechanismAnimations.get(group);
                        value.set(!value.get());
                        customAndRefresh();
                    }, mouseX, mouseY);
            found++;
        }
        if (found == 0) {
            y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.settings.search_empty", search),
                    contentLeft + 12, y + 4, width - 24, 0xFFBDB4A6) + 8;
        }
        endCard(graphics, contentLeft, top, width, y);
    }

    private void drawParticles(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int w = contentRight - contentLeft;
        int y = beginCard(graphics, contentLeft, cardStart, w, Component.translatable("gui.create_gmf.card.particles"));
        y = cycleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.create_particles"),
                Component.translatable(GmfConfig.CLIENT.createParticleMode.get().translationKey()), () -> {
                    GmfConfig.CLIENT.createParticleMode.set(next(CreateParticleMode.values(),
                            GmfConfig.CLIENT.createParticleMode.get()));
                    customAndSave();
                }, () -> {
                    GmfConfig.CLIENT.createParticleMode.set(previous(CreateParticleMode.values(),
                            GmfConfig.CLIENT.createParticleMode.get()));
                    customAndSave();
                }, Component.translatable("tooltip.create_gmf.create_particles"), mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.filter_create_particles"),
                GmfConfig.CLIENT.filterCreateParticles.get(), () -> {
                    GmfConfig.CLIENT.filterCreateParticles.set(!GmfConfig.CLIENT.filterCreateParticles.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.filter_fluid_particles"),
                GmfConfig.CLIENT.filterFluidParticles.get(), () -> {
                    GmfConfig.CLIENT.filterFluidParticles.set(!GmfConfig.CLIENT.filterFluidParticles.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.render_steam_smoke_particles"),
                GmfConfig.CLIENT.renderSteamSmokeParticles.get(), () -> {
                    GmfConfig.CLIENT.renderSteamSmokeParticles.set(!GmfConfig.CLIENT.renderSteamSmokeParticles.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.render_spark_particles"),
                GmfConfig.CLIENT.renderSparkParticles.get(), () -> {
                    GmfConfig.CLIENT.renderSparkParticles.set(!GmfConfig.CLIENT.renderSparkParticles.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.render_item_break_particles"),
                GmfConfig.CLIENT.renderItemBreakParticles.get(), () -> {
                    GmfConfig.CLIENT.renderItemBreakParticles.set(!GmfConfig.CLIENT.renderItemBreakParticles.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.render_water_splash_particles"),
                GmfConfig.CLIENT.renderWaterSplashParticles.get(), () -> {
                    GmfConfig.CLIENT.renderWaterSplashParticles.set(!GmfConfig.CLIENT.renderWaterSplashParticles.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.particles.note"), contentLeft + 12, y + 5,
                w - 24, 0xFFA1A7B3);
        endCard(graphics, contentLeft, cardStart, w, y + 8);
    }

    private void drawFlywheel(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int w = contentRight - contentLeft;
        int y = beginCard(graphics, contentLeft, cardStart, w, Component.translatable("gui.create_gmf.card.flywheel"));
        y = cycleRow(graphics, contentLeft, y, w, Component.translatable("gui.create_gmf.flywheel_renderer"),
                Component.translatable(GmfConfig.CLIENT.flywheelBackend.get().translationKey()), () -> {
                    FlywheelBackendMode next = next(FlywheelBackendMode.values(), GmfConfig.CLIENT.flywheelBackend.get());
                    GmfConfig.CLIENT.flywheelBackend.set(next);
                    GmfConfig.save();
                    FlywheelBackendController.apply(next);
                  }, () -> {
                    FlywheelBackendMode previous = previous(FlywheelBackendMode.values(), GmfConfig.CLIENT.flywheelBackend.get());
                    GmfConfig.CLIENT.flywheelBackend.set(previous);
                    GmfConfig.save();
                    FlywheelBackendController.apply(previous);
                  }, Component.translatable("tooltip.create_gmf.flywheel_renderer"), mouseX, mouseY);
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.accelerated_renderer"),
                GmfConfig.CLIENT.acceleratedRenderer.get(), () -> {
                    GmfConfig.CLIENT.acceleratedRenderer.set(!GmfConfig.CLIENT.acceleratedRenderer.get());
                    customAndSave();
                }, mouseX, mouseY);
        y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.accelerated_renderer_hint"),
                contentLeft + 12, y + 5, w - 24, 0xFFA1A7B3);
        if (RendererRestartTracker.isRestartRequired()) {
            y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.settings.flywheel_hint"), contentLeft + 12,
                    y + 5, w - 24, 0xFFFF5B52);
        }
        endCard(graphics, contentLeft, cardStart, w, y + 8);
    }

    private void drawShaders(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int w = contentRight - contentLeft;
        int y = beginCard(graphics, contentLeft, cardStart, w, Component.translatable("gui.create_gmf.card.shaders"));
        boolean active = ShaderStatusDetector.isShaderPackActive();
        graphics.drawString(font, Component.translatable(active ? "gui.create_gmf.shaders.active" : "gui.create_gmf.shaders.inactive"),
                contentLeft + 12, y + 8, active ? 0xFFF2C07C : 0xFF79B96B);
        y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.shaders.note"), contentLeft + 12, y + 30,
                w - 24, 0xFFA1A7B3);
        var overlappingOptimizers = ModCompatibilityDetector.overlappingOptimizers();
        if (!overlappingOptimizers.isEmpty()) {
            y = drawWrappedText(graphics,
                    Component.translatable("gui.create_gmf.compatibility.overlap", String.join(", ", overlappingOptimizers)),
                    contentLeft + 12, y + 8, w - 24, 0xFFFFC36B);
        }
        endCard(graphics, contentLeft, cardStart, w, y + 8);
    }

    private void drawOther(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int w = contentRight - contentLeft;
        int y = beginCard(graphics, contentLeft, cardStart, w, Component.translatable("gui.create_gmf.card.other"));
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.enable"),
                GmfConfig.CLIENT.enabled.get(), () -> {
                GmfConfig.CLIENT.enabled.set(!GmfConfig.CLIENT.enabled.get());
                customAndRefresh();
            }, mouseX, mouseY);
        endCard(graphics, contentLeft, cardStart, w, y);

        int developerTop = y + 18;
        y = beginCard(graphics, contentLeft, developerTop, w, Component.translatable("gui.create_gmf.developer.title"));
        y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.developer_mode"),
                GmfConfig.CLIENT.developerMode.get(), () -> {
                    GmfConfig.CLIENT.developerMode.set(!GmfConfig.CLIENT.developerMode.get());
                    GmfConfig.save();
                }, mouseX, mouseY);
        if (GmfConfig.CLIENT.developerMode.get()) {
            // Recording is deliberately an explicit action rather than a tiny
            // checkbox: the user can clearly see whether diagnostics are
            // currently writing reports and can stop them in one click.
            boolean recording = GmfConfig.CLIENT.developerLogging.get();
            int loggingButtonWidth = Math.min(240, w - 24);
            drawAction(graphics, contentLeft + 12, y, loggingButtonWidth,
                    Component.translatable(recording ? "gui.create_gmf.developer.stop_logging"
                            : "gui.create_gmf.developer.start_logging"),
                    false, mouseX, mouseY);
            addHitArea(contentLeft + 12, y, loggingButtonWidth, 28,
                    recording ? DeveloperDiagnostics.INSTANCE::stopLoggingAndSave
                            : DeveloperDiagnostics.INSTANCE::startLogging);
            y = drawWrappedText(graphics, Component.translatable(recording ? "gui.create_gmf.developer.logging_active"
                    : "gui.create_gmf.developer.logging_inactive"), contentLeft + 12, y + 34, w - 24,
                    recording ? 0xFF79B96B : 0xFFA1A7B3) + 8;
            y = toggleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.developer_auto_spikes"),
                    GmfConfig.CLIENT.automaticSpikeDetection.get(), () -> {
                        GmfConfig.CLIENT.automaticSpikeDetection.set(!GmfConfig.CLIENT.automaticSpikeDetection.get());
                        GmfConfig.save();
                    }, mouseX, mouseY);
            y = cycleRow(graphics, contentLeft, y, w, Component.translatable("config.create_gmf.developer_level"),
                    Component.translatable(DeveloperLogLevel.NORMAL.translationKey()), () -> { }, () -> { },
                    Component.translatable("tooltip.create_gmf.developer_level"), mouseX, mouseY);
            y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.developer.log_folder",
                    DeveloperDiagnostics.INSTANCE.logPath()), contentLeft + 12, y + 3, w - 24, 0xFFA1A7B3) + 8;
            y = developerAction(graphics, y, "open_folder", DeveloperDiagnostics.INSTANCE::openLogFolder, mouseX, mouseY);
            y = developerAction(graphics, y, "copy_path", DeveloperDiagnostics.INSTANCE::copyLogPath, mouseX, mouseY);
            y = developerAction(graphics, y, "mark_problem", DeveloperDiagnostics.INSTANCE::requestMarker, mouseX, mouseY);
            y = developerAction(graphics, y, "save_report", DeveloperDiagnostics.INSTANCE::requestManualCapture, mouseX, mouseY);
            y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.developer.last_event",
                    DeveloperDiagnostics.INSTANCE.lastEventText()), contentLeft + 12, y + 4, w - 24, 0xFFF2C07C);
            Component actionMessage = DeveloperDiagnostics.INSTANCE.lastActionMessage();
            if (!actionMessage.getString().isBlank()) {
                y = drawWrappedText(graphics, actionMessage,
                        contentLeft + 12, y + 4, w - 24, 0xFFA1A7B3);
            }
        }
        endCard(graphics, contentLeft, developerTop, w, y + 8);
    }

    private int developerAction(GuiGraphics g, int y, String key, Runnable action, int mx, int my) {
        int w = Math.min(240, contentRight - contentLeft - 24);
        drawAction(g, contentLeft + 12, y, w, Component.translatable("gui.create_gmf.developer." + key), false, mx, my);
        addHitArea(contentLeft + 12, y, w, 28, action);
        return y + 33;
    }

    private void drawFeedback(GuiGraphics graphics, int mouseX, int mouseY) {
        beginContent();
        int w = contentRight - contentLeft;
        int y = beginCard(graphics, contentLeft, cardStart, w, Component.translatable("gui.create_gmf.card.feedback"));
        y = drawWrappedText(graphics, Component.translatable("gui.create_gmf.feedback.description"), contentLeft + 12,
                y + 6, w - 24, 0xFFE4E0D8) + 8;
        drawAction(graphics, contentLeft + 12, y, Math.min(180, w - 24), Component.translatable("gui.create_gmf.feedback.github"), false,
                mouseX, mouseY);
        addHitArea(contentLeft + 12, y, Math.min(180, w - 24), 28, () -> Util.getPlatform().openUri(FEEDBACK_URL));
        endCard(graphics, contentLeft, cardStart, w, y + 40);
    }

    private void beginContent() {
        contentLeft = panelLeft + sidebarWidth() + 8;
        contentRight = panelRight - 10;
    }

    private int contentViewportBottom() {
        return height - 41;
    }

    private int sidebarWidth() {
        return Math.clamp((panelRight - panelLeft) / 5, 108, 166);
    }

    private int beginCard(GuiGraphics graphics, int x, int y, int width, Component title) {
        surface(graphics, x, y, width, 25, 0xFF343742, 0xFF20232B);
        graphics.drawString(font, trim(title, width - 24), x + 12, y + 9, 0xFFF0D7B4, false);
        return y + 33;
    }

    private void endCard(GuiGraphics graphics, int x, int top, int width, int bottom) {
        graphics.fill(x, top + 20, x + 1, bottom + 6, 0xFF343742);
        graphics.fill(x + width - 1, top + 20, x + width, bottom + 6, 0xFF343742);
        graphics.fill(x + 1, bottom + 6, x + width - 1, bottom + 7, 0xFF343742);
        drawnContentBottom = Math.max(drawnContentBottom, bottom + 8);
    }

    private int toggleRow(GuiGraphics graphics, int x, int y, int width, Component label, boolean value,
            Runnable action, int mouseX, int mouseY) {
        int labelBottom = drawWrappedRowLabel(graphics, x, y, width - 64, label);
        int toggleX = x + width - 48;
        drawToggle(graphics, toggleX, y, value, mouseX, mouseY);
        addHitArea(toggleX, y, 36, 16, action);
        return Math.max(y + 29, labelBottom + 10);
    }

    private int cycleRow(GuiGraphics graphics, int x, int y, int width, Component label, Component value,
            Runnable forwardAction, Runnable backwardAction, Component tooltip, int mouseX, int mouseY) {
        int valueWidth = Math.clamp(width / 3, 92, 150);
        int labelBottom = drawWrappedRowLabel(graphics, x, y, width - valueWidth - 20, label);
        int valueX = x + width - valueWidth - 10;
        drawValue(graphics, valueX, y - 3, valueWidth, value, mouseX, mouseY);
        addHitArea(valueX, y - 3, valueWidth, 20, forwardAction, backwardAction);
        // Tooltips belong to the explanation text only.  The value box remains a
        // purely interactive control, so hovering it never obscures the option.
        addTooltipArea(x, y, width - valueWidth - 20, Math.max(20, labelBottom - y + 4), tooltip);
        return Math.max(y + 29, labelBottom + 10);
    }

    private int sliderRow(GuiGraphics graphics, int x, int y, int width, Component label, int value, int min, int max,
            java.util.function.IntConsumer setter, Component tooltip, int mouseX, int mouseY) {
        // Full animations are intentionally limited to 0–32 blocks.  The
        // separate control row leaves enough horizontal precision for each
        // individual block value and makes the range readable at a glance.
        int labelBottom = drawWrappedRowLabel(graphics, x, y, width - 20, label);
        int controlsY = labelBottom + 5;
        int inputX = x + width - 44;
        int barLeft = x + 12;
        int barRight = inputX - 12;
        graphics.fill(barLeft, controlsY + 7, barRight, controlsY + 9, 0xFF594832);
        // Reference marks every four blocks (0, 4, …, 32) make it clear that
        // this is a short, precise slider instead of a continuous 256 range.
        for (int tick = min; tick <= max; tick += 4) {
            int tickX = barLeft + (int) Math.round((barRight - barLeft) * (tick - min) / (double) (max - min));
            graphics.fill(tickX, controlsY + 5, tickX + 1, controlsY + 11, 0xFF8D7043);
        }
        int knob = barLeft + (int) ((barRight - barLeft) * (value - min) / (double) (max - min));
        graphics.fill(barLeft, controlsY + 7, knob, controlsY + 9, 0xFFE9B367);
        surface(graphics, knob - 5, controlsY + 3, 10, 10, 0xFFFFD798, 0xFFE9B367);
        if (animationDistanceInput != null) {
            if (!animationDistanceInput.isFocused() && !animationDistanceInput.getValue().equals(Integer.toString(value))) {
                syncingAnimationDistanceInput = true;
                try {
                    animationDistanceInput.setValue(Integer.toString(value));
                } finally {
                    syncingAnimationDistanceInput = false;
                }
            }
            drawValueBackground(graphics, inputX, controlsY - 3, 38, mouseX, mouseY);
            String inputValue = animationDistanceInput.getValue();
            graphics.drawCenteredString(font, inputValue, inputX + 19, controlsY + 3, 0xFFE7E9ED);
            // Retain a visible caret while the keyboard field owns focus.  It
            // is deliberately drawn beside the centred text instead of letting
            // EditBox reintroduce its left-aligned, clipped rendering.
            if (animationDistanceInput.isFocused() && (Util.getMillis() / 500L) % 2L == 0L) {
                int caretX = inputX + 19 + font.width(inputValue) / 2 + 1;
                graphics.fill(caretX, controlsY + 3, caretX + 1, controlsY + 12, 0xFFF2C07C);
            }
        } else {
            drawValue(graphics, inputX, controlsY - 3, 38, Component.literal(Integer.toString(value)), mouseX, mouseY);
        }
        animationSliderLeft = barLeft;
        animationSliderRight = barRight;
        animationSliderTop = controlsY - scrollOffset - 3;
        animationSliderBottom = animationSliderTop + 22;
        animationSliderSetter = setter;
        if (animationDistanceInput != null) {
            // Keep the input hit area as wide as the complete value box.  A
            // dynamically narrowed EditBox left too little internal space and
            // clipped the first digit of values such as 10 or 32.
            animationDistanceInput.setX(inputX);
            // The surrounding value box is 20 px tall and the Minecraft font
            // is 9 px tall.  Put the text baseline in the visual centre rather
            // than at the top edge of the borderless EditBox.
            animationDistanceInput.setY(controlsY - scrollOffset + 2);
            animationDistanceInput.setWidth(38);
            animationDistanceInput.setHeight(16);
            animationDistanceInput.visible = controlsY - scrollOffset >= VIEW_TOP
                    && controlsY - scrollOffset + 16 <= contentViewportBottom();
            if (!animationDistanceInput.visible && animationDistanceInput.isFocused()) setFocused(null);
            // Keep the complete visual value field clickable, even though the
            // edit control is intentionally only as wide as its centred text.
            addHitArea(inputX, controlsY - 3, 38, 20, this::focusAnimationDistanceInput);
        }
        // Keep the hint on the label instead of the slider or number field.
        addTooltipArea(x, y, width - 20, Math.max(22, labelBottom - y + 5), tooltip);
        return controlsY + 28;
    }

    private void focusAnimationDistanceInput() {
        if (animationDistanceInput == null || !animationDistanceInput.visible) return;
        setFocused(animationDistanceInput);
        animationDistanceInput.setFocused(true);
        animationDistanceInput.moveCursorToEnd(false);
        animationDistanceInput.setHighlightPos(0);
    }

    private void drawRowLabel(GuiGraphics graphics, int x, int y, int width, Component label) {
        graphics.drawString(font, trim(label, Math.max(36, width - 10)), x + 12, y + 3, 0xFFE7E9ED);
    }

    private int drawWrappedRowLabel(GuiGraphics graphics, int x, int y, int width, Component label) {
        int lineY = y + 3;
        int lastLineY = lineY;
        for (var line : font.split(label, Math.max(40, width - 12))) {
            graphics.drawString(font, line, x + 12, lineY, 0xFFE7E9ED);
            lastLineY = lineY;
            lineY += font.lineHeight + 1;
        }
        return lastLineY + font.lineHeight;
    }

    private void drawToggle(GuiGraphics graphics, int x, int y, boolean value, int mouseX, int mouseY) {
        boolean hover = contains(x, y, 36, 16, mouseX, mouseY);
        surface(graphics, x, y, 36, 16, hover ? 0xFFFFD798 : value ? 0xFFE0AC62 : 0xFF535967,
                value ? 0xFF9E733A : 0xFF383D48);
        int color = value ? 0xFFFFF0D6 : 0xFFB5BAC5;
        surface(graphics, x + (value ? 23 : 3), y + 3, 10, 10, color, color);
    }

    private void drawValue(GuiGraphics graphics, int x, int y, int width, Component value, int mouseX, int mouseY) {
        drawValueBackground(graphics, x, y, width, mouseX, mouseY);
        graphics.drawCenteredString(font, trim(value, width - 8), x + width / 2, y + 6, 0xFFE7E9ED);
    }

    private void drawValueBackground(GuiGraphics graphics, int x, int y, int width, int mouseX, int mouseY) {
        boolean hover = contains(x, y, width, 20, mouseX, mouseY);
        surface(graphics, x, y, width, 20, hover ? 0xFFEDB86A : 0xFF3C404B, hover ? 0xFF38332D : 0xFF292C35);
    }

    private void drawDropdownValue(GuiGraphics graphics, int x, int y, int width, Component value, boolean open,
            int mouseX, int mouseY) {
        boolean hover = contains(x, y, width, 28, mouseX, mouseY);
        surface(graphics, x, y, width, 28, hover ? 0xFFEDB86A : 0xFF765B36, 0xFF342C22);
        graphics.drawString(font, trim(value, width - 28), x + 9, y + 10, 0xFFE2DDD5);
        graphics.drawString(font, Component.literal(open ? "▲" : "▼"), x + width - 18, y + 10, 0xFFF2C07C);
    }

    private int drawWrappedText(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        int lineY = y;
        for (var line : font.split(text, Math.max(20, maxWidth))) {
            graphics.drawString(font, line, x, lineY, color);
            lineY += font.lineHeight + 2;
        }
        return lineY;
    }

    private void drawScrollbar(GuiGraphics graphics) {
        if (maxScroll <= 0) return;
        int top = VIEW_TOP;
        int bottom = contentViewportBottom();
        int trackX = contentRight + 3;
        graphics.fill(trackX, top, trackX + 2, bottom, 0xFF3B3023);
        int viewportHeight = bottom - top;
        int contentHeight = viewportHeight + maxScroll;
        int thumbHeight = Math.max(18, viewportHeight * viewportHeight / Math.max(1, contentHeight));
        int thumbY = top + (viewportHeight - thumbHeight) * scrollOffset / Math.max(1, maxScroll);
        graphics.fill(trackX - 1, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFF2C07C);
    }

    private void drawAction(GuiGraphics graphics, int x, int y, int width, Component label, boolean selected,
            int mouseX, int mouseY) {
        drawAction(graphics, x, y, width, 28, label, selected, mouseX, mouseY);
    }

    private void drawAction(GuiGraphics graphics, int x, int y, int width, int height, Component label,
            boolean selected, int mouseX, int mouseY) {
        boolean hover = contains(x, y, width, height, mouseX, mouseY);
        surface(graphics, x, y, width, height, hover ? 0xFFEDB86A : 0xFF3C404B,
                hover ? 0xFF38332D : 0xFF292C35);
        graphics.drawCenteredString(font, trim(label, width - 8), x + width / 2, y + (height - 8) / 2,
                selected ? 0xFFFFE0A2 : 0xFFE2DDD5);
    }

    private void addHitArea(int x, int y, int width, int height, Runnable action) {
        addHitArea(x, y, width, height, action, null);
    }

    private void addHitArea(int x, int y, int width, int height, Runnable primaryAction, Runnable secondaryAction) {
        int screenY = drawingScrollableContent ? y - scrollOffset : y;
        if (drawingScrollableContent) {
            int end = Math.min(screenY + height, contentViewportBottom());
            screenY = Math.max(VIEW_TOP, screenY);
            height = end - screenY;
            if (height <= 0) return;
        }
        hitAreas.add(new HitArea(x, screenY, width, height, primaryAction, secondaryAction));
    }

    private void addTooltipArea(int x, int y, int width, int height, Component tooltip) {
        int screenY = drawingScrollableContent ? y - scrollOffset : y;
        if (drawingScrollableContent) {
            int end = Math.min(screenY + height, contentViewportBottom());
            screenY = Math.max(VIEW_TOP, screenY);
            height = end - screenY;
            if (height <= 0) return;
        }
        tooltipAreas.add(new TooltipArea(x, screenY, width, height, tooltip));
    }

    private void drawTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int index = tooltipAreas.size() - 1; index >= 0; index--) {
            TooltipArea area = tooltipAreas.get(index);
            if (area.contains(mouseX, mouseY)) {
                // Vanilla's single-Component overload does not wrap.  Split the
                // text first so longer explanations remain readable on screen.
                int tooltipWidth = Math.min(360, Math.max(180, width / 3));
                graphics.renderTooltip(font, font.split(area.tooltip(), tooltipWidth), mouseX, mouseY);
                return;
            }
        }
    }

    private Component trim(Component text, int maxWidth) {
        String value = text.getString();
        if (font.width(value) <= maxWidth) return text;
        return Component.literal(font.plainSubstrByWidth(value, Math.max(1, maxWidth - 6)) + "…");
    }

    private boolean matches(MechanismAnimationGroup group) {
        if (search.isBlank()) return true;
        String needle = search.toLowerCase(Locale.ROOT).trim();
        String haystack = Component.translatable(group.translationKey()).getString() + " "
                + Component.translatable(group.translationKey() + ".search").getString() + " "
                + group.name() + " " + group.configKey();
        return haystack.toLowerCase(Locale.ROOT).contains(needle);
    }

    private boolean allMechanismsEnabled() {
        return GmfConfig.CLIENT.mechanismAnimations.values().stream().allMatch(value -> value.get());
    }

    private int enabledMechanismCount() {
        return (int) GmfConfig.CLIENT.mechanismAnimations.values().stream().filter(value -> value.get()).count();
    }

    private void toggleAllMechanisms() {
        boolean next = !allMechanismsEnabled();
        GmfConfig.CLIENT.mechanismAnimations.values().forEach(value -> value.set(next));
        customAndRefresh();
    }

    private void reset() {
        GmfConfig.resetAll();
        rebuildSearchBox();
        FlywheelBackendController.apply(FlywheelBackendMode.DEFAULT);
        DistantAnimationController.refreshLoadedKinetics();
    }

    private void customAndSave() {
        GmfConfig.CLIENT.pcProfile.set(PcProfile.CUSTOM);
        GmfConfig.save();
    }

    private void customAndRefresh() {
        customAndSave();
        DistantAnimationController.refreshLoadedKinetics();
    }

    private void applyAnimationDistanceText(String text) {
        if (syncingAnimationDistanceInput) return;
        if (text.isBlank()) return;
        try {
            setAnimationDistance(Math.clamp(Integer.parseInt(text), 0, MAX_ANIMATION_DISTANCE));
        } catch (NumberFormatException ignored) {
            // The input filter permits digits only; keeping the last valid setting is intentional.
        }
    }

    private void setAnimationDistance(int value) {
        int clamped = Math.clamp(value, 0, MAX_ANIMATION_DISTANCE);
        int previous = GmfConfig.CLIENT.distantAnimationDistance.get().intValue();
        GmfConfig.CLIENT.distantAnimationDistance.set((double) clamped);
        if (animationDistanceInput != null) {
            // Keep the value box in sync even when it still has keyboard focus:
            // the slider and direct numeric input must always show one value.
            // EditBox#setValue notifies its responder, so suppress that callback.
            syncingAnimationDistanceInput = true;
            try {
                animationDistanceInput.setValue(Integer.toString(clamped));
            } finally {
                syncingAnimationDistanceInput = false;
            }
        }
        if (previous == clamped) return;

        // Dragging may generate many mouse events per frame.  Apply the visible
        // change immediately, but save and rebuild kinetic render state once on
        // mouse release instead of repeatedly while the knob moves.
        if (updatingAnimationDistanceFromSlider) {
            animationDistanceChangedDuringDrag = true;
            GmfConfig.CLIENT.pcProfile.set(PcProfile.CUSTOM);
            return;
        }
        customAndRefresh();
    }

    private boolean isOverAnimationSlider(double mouseX, double mouseY) {
        return animationSliderSetter != null && mouseY >= VIEW_TOP && mouseY < contentViewportBottom()
                && mouseX >= animationSliderLeft - 5 && mouseX <= animationSliderRight + 5
                && mouseY >= animationSliderTop && mouseY < animationSliderBottom;
    }

    private void updateAnimationSlider(double mouseX) {
        if (animationSliderSetter == null) return;
        double fraction = Math.clamp((mouseX - animationSliderLeft)
                / (double) Math.max(1, animationSliderRight - animationSliderLeft), 0.0D, 1.0D);
        updatingAnimationDistanceFromSlider = true;
        try {
            animationSliderSetter.accept((int) Math.round(fraction * MAX_ANIMATION_DISTANCE));
        } finally {
            updatingAnimationDistanceFromSlider = false;
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private void switchPage(Page newPage) {
        if (page == newPage && !individualMechanismsOpen) return;
        individualMechanismsOpen = false;
        page = newPage;
        scrollOffset = 0;
        maxScroll = 0;
        rebuildSearchBox();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (animationDistanceInput != null && animationDistanceInput.isFocused()) {
            setFocused(null);
            if (animationDistanceInput.getValue().isBlank()) {
                setAnimationDistance(GmfConfig.CLIENT.distantAnimationDistance.get().intValue());
            }
        }
        if (button == 0 && isOverAnimationSlider(mouseX, mouseY)) {
            draggingAnimationDistance = true;
            animationDistanceChangedDuringDrag = false;
            updateAnimationSlider(mouseX);
            playClickSound();
            return true;
        }
        if (button == 0 || button == 1) {
            for (int index = hitAreas.size() - 1; index >= 0; index--) {
                HitArea area = hitAreas.get(index);
                if (area.contains(mouseX, mouseY)) {
                    if (button == 1 && area.secondaryAction() == null) continue;
                    Runnable action = button == 1 && area.secondaryAction() != null
                            ? area.secondaryAction() : area.primaryAction();
                    action.run();
                    playClickSound();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingAnimationDistance && button == 0) {
            updateAnimationSlider(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && draggingAnimationDistance) {
            draggingAnimationDistance = false;
            if (animationDistanceChangedDuringDrag) {
                animationDistanceChangedDuringDrag = false;
                customAndRefresh();
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= contentLeft && mouseX < contentRight && mouseY >= VIEW_TOP && mouseY < contentViewportBottom()
                && maxScroll > 0) {
            scrollOffset = Math.clamp(scrollOffset - (int) Math.round(scrollY * 28), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    private static boolean contains(int x, int y, int width, int height, int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    private static <T> T next(T[] values, T current) {
        for (int index = 0; index < values.length; index++) {
            if (values[index] == current) return values[(index + 1) % values.length];
        }
        return values[0];
    }

    private static int next(int[] values, int current) {
        for (int value : values) if (value > current) return value;
        return values[0];
    }

    private static <T> T previous(T[] values, T current) {
        for (int index = 0; index < values.length; index++) {
            if (values[index] == current) return values[(index - 1 + values.length) % values.length];
        }
        return values[values.length - 1];
    }

    private static int previous(int[] values, int current) {
        for (int index = values.length - 1; index >= 0; index--) if (values[index] < current) return values[index];
        return values[values.length - 1];
    }

    private record HitArea(int x, int y, int width, int height, Runnable primaryAction, Runnable secondaryAction) {
        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }
    }

    private record TooltipArea(int x, int y, int width, int height, Component tooltip) {
        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }
    }

    private enum Page {
        MECHANISMS("gui.create_gmf.nav.mechanisms", "⚙"),
        PARTICLES("gui.create_gmf.nav.particles", "✦"),
        FLYWHEEL("gui.create_gmf.nav.flywheel", "◎"),
        SHADERS("gui.create_gmf.nav.shaders", "☀"),
        OTHER("gui.create_gmf.nav.other", "≡"),
        FEEDBACK("gui.create_gmf.nav.feedback", "✉");

        private final String key;
        private final String symbol;

        Page(String key, String symbol) {
            this.symbol = symbol;
            this.key = key;
        }
    }
}
