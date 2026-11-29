package me.visoxd.customhandmodel.gui;

import me.visoxd.customhandmodel.config.ConfigManager;
import me.visoxd.customhandmodel.config.HandModelConfig;
import me.visoxd.customhandmodel.gui.widgets.PrecisionSlider;
import me.visoxd.customhandmodel.presets.PresetManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class HandModelConfigScreen extends Screen {
    public enum Tab {
        POSITION("Position"),
        ANIMATIONS("Animations"),
        OFFHAND("Offhand"),
        PRESETS("Presets");

        private final String title;

        Tab(String title) {
            this.title = title;
        }

        public String getTitle() {
            return title;
        }
    }

    private final Screen parent;
    private Tab currentTab = Tab.POSITION;
    private EditBox presetInput;

    public HandModelConfigScreen(Screen parent) {
        super(Component.literal("Custom Hand Model Configuration"));
        this.parent = parent;
    }

    public static Screen create(Screen parent) {
        return new HandModelConfigScreen(parent);
    }

    @Override
    protected void init() {
        clearWidgets();
        int centerX = this.width / 2;

        // Tab navigation buttons
        int tabWidth = 84;
        int tabSpacing = 6;
        int totalTabsWidth = (tabWidth * 4) + (tabSpacing * 3);
        int tabStartX = centerX - (totalTabsWidth / 2);
        int tabY = 28;

        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            int x = tabStartX + i * (tabWidth + tabSpacing);
            boolean isSelected = (tab == currentTab);
            String title = (isSelected ? "§6▶ §l" : "§7") + tab.getTitle();
            addRenderableWidget(Button.builder(Component.literal(title), b -> {
                currentTab = tab;
                init();
            }).bounds(x, tabY, tabWidth, 20).build());
        }

        // Content area setup
        int contentY = 66;
        int colWidth = 170;
        int gap = 14;
        int leftCol = centerX - colWidth - (gap / 2);
        int rightCol = centerX + (gap / 2);

        HandModelConfig config = ConfigManager.get();

        switch (currentTab) {
            case POSITION -> initPositionTab(leftCol, rightCol, contentY, config);
            case ANIMATIONS -> initAnimationsTab(leftCol, rightCol, contentY, config);
            case OFFHAND -> initOffhandTab(leftCol, rightCol, contentY, config);
            case PRESETS -> initPresetsTab(centerX, contentY);
        }

        // Bottom footer buttons
        int btnWidth = 110;
        int btnGap = 8;
        int footerX = centerX - ((btnWidth * 2) + btnGap) / 2;
        int footerY = this.height - 28;

        addRenderableWidget(Button.builder(Component.literal("§cReset Defaults"), b -> {
            ConfigManager.get().copyFrom(new HandModelConfig());
            ConfigManager.save();
            init();
        }).bounds(footerX, footerY, btnWidth, 20).build());

        addRenderableWidget(Button.builder(Component.literal("§fDone"), b -> onClose())
                .bounds(footerX + btnWidth + btnGap, footerY, btnWidth, 20).build());
    }

    private void initPositionTab(int leftCol, int rightCol, int y, HandModelConfig config) {
        int rowHeight = 24;

        // Position Sliders (Left Column)
        PrecisionSlider scaleSlider = new PrecisionSlider(leftCol, y, 170, 20, "Scale", 0.05, 1.5, config.position.scale, 0.01, false, val -> {
            config.position.scale = val.floatValue();
            ConfigManager.save();
        });
        scaleSlider.setTooltip(Tooltip.create(Component.literal("Changes the overall size of the item in your main hand.")));
        addRenderableWidget(scaleSlider);

        PrecisionSlider xSlider = new PrecisionSlider(leftCol, y + rowHeight, 170, 20, "X Offset", -150, 150, config.position.xOffset, 1, true, val -> {
            config.position.xOffset = val.intValue();
            ConfigManager.save();
        });
        xSlider.setTooltip(Tooltip.create(Component.literal("Moves the item left or right.")));
        addRenderableWidget(xSlider);

        PrecisionSlider ySlider = new PrecisionSlider(leftCol, y + rowHeight * 2, 170, 20, "Y Offset", -150, 150, config.position.yOffset, 1, true, val -> {
            config.position.yOffset = val.intValue();
            ConfigManager.save();
        });
        ySlider.setTooltip(Tooltip.create(Component.literal("Moves the item up or down.")));
        addRenderableWidget(ySlider);

        PrecisionSlider zSlider = new PrecisionSlider(leftCol, y + rowHeight * 3, 170, 20, "Z Offset", -150, 150, config.position.zOffset, 1, true, val -> {
            config.position.zOffset = val.intValue();
            ConfigManager.save();
        });
        zSlider.setTooltip(Tooltip.create(Component.literal("Moves the item closer or further from the camera.")));
        addRenderableWidget(zSlider);

        // Rotation Sliders (Right Column)
        PrecisionSlider rotXSlider = new PrecisionSlider(rightCol, y, 170, 20, "Rot X", -180, 180, config.position.rotX, 1, false, val -> {
            config.position.rotX = val.floatValue();
            ConfigManager.save();
        });
        rotXSlider.setTooltip(Tooltip.create(Component.literal("Rotates the item up or down (pitch).")));
        addRenderableWidget(rotXSlider);

        PrecisionSlider rotYSlider = new PrecisionSlider(rightCol, y + rowHeight, 170, 20, "Rot Y", -180, 180, config.position.rotY, 1, false, val -> {
            config.position.rotY = val.floatValue();
            ConfigManager.save();
        });
        rotYSlider.setTooltip(Tooltip.create(Component.literal("Rotates the item left or right (yaw).")));
        addRenderableWidget(rotYSlider);

        PrecisionSlider rotZSlider = new PrecisionSlider(rightCol, y + rowHeight * 2, 170, 20, "Rot Z", -180, 180, config.position.rotZ, 1, false, val -> {
            config.position.rotZ = val.floatValue();
            ConfigManager.save();
        });
        rotZSlider.setTooltip(Tooltip.create(Component.literal("Tilts the item side to side (roll).")));
        addRenderableWidget(rotZSlider);

        // Only If Item Checkbox (Bottom Right)
        Checkbox onlyIfItemBox = Checkbox.builder(Component.literal("Only If Item"), this.font)
                .pos(rightCol, y + rowHeight * 3)
                .selected(config.position.onlyIfItem)
                .tooltip(Tooltip.create(Component.literal("Renders empty bare hands in the default vanilla position.")))
                .onValueChange((cb, val) -> {
                    config.position.onlyIfItem = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(onlyIfItemBox);
    }

    private void initAnimationsTab(int leftCol, int rightCol, int y, HandModelConfig config) {
        int rowHeight = 24;

        // Speed & Checkboxes (Left Column)
        PrecisionSlider speedSlider = new PrecisionSlider(leftCol, y, 170, 20, "Swing Speed", 0.1, 3.0, config.animations.swingSpeed, 0.01, false, val -> {
            config.animations.swingSpeed = val.floatValue();
            ConfigManager.save();
        });
        speedSlider.setTooltip(Tooltip.create(Component.literal("Adjusts how fast your swing animation plays.")));
        addRenderableWidget(speedSlider);

        Checkbox constantSpeedBox = Checkbox.builder(Component.literal("Constant Speed"), this.font)
                .pos(leftCol, y + rowHeight)
                .selected(config.animations.constantSwingSpeed)
                .tooltip(Tooltip.create(Component.literal("Makes the swing animation speed constant regardless of haste.")))
                .onValueChange((cb, val) -> {
                    config.animations.constantSwingSpeed = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(constantSpeedBox);

        Checkbox blockHitBox = Checkbox.builder(Component.literal("Block Hitting (1.8)"), this.font)
                .pos(leftCol, y + rowHeight * 2)
                .selected(config.animations.blockHitting)
                .tooltip(Tooltip.create(Component.literal("Restores the classic 1.8 style block-hitting animation.")))
                .onValueChange((cb, val) -> {
                    config.animations.blockHitting = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(blockHitBox);

        Checkbox bobbingBox = Checkbox.builder(Component.literal("Suppress Bobbing"), this.font)
                .pos(leftCol, y + rowHeight * 3)
                .selected(config.animations.suppressBobbing)
                .tooltip(Tooltip.create(Component.literal("Disables the view bobbing effect when walking.")))
                .onValueChange((cb, val) -> {
                    config.animations.suppressBobbing = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(bobbingBox);

        // Drift & Arc (Right Column)
        PrecisionSlider driftXSlider = new PrecisionSlider(rightCol, y, 170, 20, "Drift X", -150, 150, config.animations.swingDriftX, 1, true, val -> {
            config.animations.swingDriftX = val.intValue();
            ConfigManager.save();
        });
        driftXSlider.setTooltip(Tooltip.create(Component.literal("Changes the X position during the swing animation.")));
        addRenderableWidget(driftXSlider);

        PrecisionSlider driftYSlider = new PrecisionSlider(rightCol, y + rowHeight, 170, 20, "Drift Y", -150, 150, config.animations.swingDriftY, 1, true, val -> {
            config.animations.swingDriftY = val.intValue();
            ConfigManager.save();
        });
        driftYSlider.setTooltip(Tooltip.create(Component.literal("Changes the Y position during the swing animation.")));
        addRenderableWidget(driftYSlider);

        PrecisionSlider driftZSlider = new PrecisionSlider(rightCol, y + rowHeight * 2, 170, 20, "Drift Z", -150, 150, config.animations.swingDriftZ, 1, true, val -> {
            config.animations.swingDriftZ = val.intValue();
            ConfigManager.save();
        });
        driftZSlider.setTooltip(Tooltip.create(Component.literal("Changes the Z position during the swing animation.")));
        addRenderableWidget(driftZSlider);

        PrecisionSlider arcXSlider = new PrecisionSlider(rightCol, y + rowHeight * 3, 170, 20, "Arc X", -150, 150, config.animations.swingArcX, 1, true, val -> {
            config.animations.swingArcX = val.intValue();
            ConfigManager.save();
        });
        arcXSlider.setTooltip(Tooltip.create(Component.literal("Adjusts the X rotation arc of the swing.")));
        addRenderableWidget(arcXSlider);

        PrecisionSlider arcYSlider = new PrecisionSlider(rightCol, y + rowHeight * 4, 170, 20, "Arc Y", -150, 150, config.animations.swingArcY, 1, true, val -> {
            config.animations.swingArcY = val.intValue();
            ConfigManager.save();
        });
        arcYSlider.setTooltip(Tooltip.create(Component.literal("Adjusts the Y rotation arc of the swing.")));
        addRenderableWidget(arcYSlider);

        PrecisionSlider arcZSlider = new PrecisionSlider(rightCol, y + rowHeight * 5, 170, 20, "Arc Z", -150, 150, config.animations.swingArcZ, 1, true, val -> {
            config.animations.swingArcZ = val.intValue();
            ConfigManager.save();
        });
        arcZSlider.setTooltip(Tooltip.create(Component.literal("Adjusts the Z rotation arc of the swing.")));
        addRenderableWidget(arcZSlider);
    }

    private void initOffhandTab(int leftCol, int rightCol, int y, HandModelConfig config) {
        int rowHeight = 24;

        // Mirror Main Hand Checkbox (Top Left)
        Checkbox mirrorBox = Checkbox.builder(Component.literal("§6Mirror Main Hand"), this.font)
                .pos(leftCol, y)
                .selected(config.offhand.mirrorMainHand)
                .tooltip(Tooltip.create(Component.literal("Automatically mirrors the main hand position and rotation (On by default).")))
                .onValueChange((cb, val) -> {
                    config.offhand.mirrorMainHand = val;
                    ConfigManager.save();
                    init();
                }).build();
        addRenderableWidget(mirrorBox);

        // Offhand Scale
        PrecisionSlider offScaleSlider = new PrecisionSlider(leftCol, y + rowHeight, 170, 20, "Offhand Scale", 0.05, 1.5, config.offhand.offScale, 0.01, false, val -> {
            config.offhand.offScale = val.floatValue();
            ConfigManager.save();
        });
        offScaleSlider.setTooltip(Tooltip.create(Component.literal("Changes the overall size of the item in your offhand.")));
        addRenderableWidget(offScaleSlider);

        if (!config.offhand.mirrorMainHand) {
            // Independent Offhand Position Sliders (Left Column)
            PrecisionSlider offXSlider = new PrecisionSlider(leftCol, y + rowHeight * 2, 170, 20, "Off X", -150, 150, config.offhand.offX, 1, true, val -> {
                config.offhand.offX = val.intValue();
                ConfigManager.save();
            });
            addRenderableWidget(offXSlider);

            PrecisionSlider offYSlider = new PrecisionSlider(leftCol, y + rowHeight * 3, 170, 20, "Off Y", -150, 150, config.offhand.offY, 1, true, val -> {
                config.offhand.offY = val.intValue();
                ConfigManager.save();
            });
            addRenderableWidget(offYSlider);

            PrecisionSlider offZSlider = new PrecisionSlider(leftCol, y + rowHeight * 4, 170, 20, "Off Z", -150, 150, config.offhand.offZ, 1, true, val -> {
                config.offhand.offZ = val.intValue();
                ConfigManager.save();
            });
            addRenderableWidget(offZSlider);

            // Independent Offhand Rotation Sliders (Right Column)
            PrecisionSlider offRotXSlider = new PrecisionSlider(rightCol, y, 170, 20, "Off Rot X", -180, 180, config.offhand.offRotX, 1, false, val -> {
                config.offhand.offRotX = val.floatValue();
                ConfigManager.save();
            });
            addRenderableWidget(offRotXSlider);

            PrecisionSlider offRotYSlider = new PrecisionSlider(rightCol, y + rowHeight, 170, 20, "Off Rot Y", -180, 180, config.offhand.offRotY, 1, false, val -> {
                config.offhand.offRotY = val.floatValue();
                ConfigManager.save();
            });
            addRenderableWidget(offRotYSlider);

            PrecisionSlider offRotZSlider = new PrecisionSlider(rightCol, y + rowHeight * 2, 170, 20, "Off Rot Z", -180, 180, config.offhand.offRotZ, 1, false, val -> {
                config.offhand.offRotZ = val.floatValue();
                ConfigManager.save();
            });
            addRenderableWidget(offRotZSlider);
        }

        // Extras (Right Column below rotations or starting at y when mirrored)
        int extrasY = config.offhand.mirrorMainHand ? y : y + (rowHeight * 3);

        Checkbox counterRotBox = Checkbox.builder(Component.literal("Counter Rot"), this.font)
                .pos(rightCol, extrasY)
                .selected(config.offhand.swingCounterRotation)
                .tooltip(Tooltip.create(Component.literal("Expert option to re-center the default swing axis when using Arc Y/Z.")))
                .onValueChange((cb, val) -> {
                    config.offhand.swingCounterRotation = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(counterRotBox);

        Checkbox reEquipBox = Checkbox.builder(Component.literal("Cancel ReEquip"), this.font)
                .pos(rightCol, extrasY + rowHeight)
                .selected(config.offhand.cancelReEquip)
                .tooltip(Tooltip.create(Component.literal("Prevents the sword from going down and up when switching slots.")))
                .onValueChange((cb, val) -> {
                    config.offhand.cancelReEquip = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(reEquipBox);

        int armItemY = config.offhand.mirrorMainHand ? y + (rowHeight * 2) : extrasY + (rowHeight * 2);

        Checkbox affectItemBox = Checkbox.builder(Component.literal("Affect Item"), this.font)
                .pos(rightCol, armItemY)
                .selected(config.offhand.affectItem)
                .tooltip(Tooltip.create(Component.literal("Applies the position settings to items you are holding.")))
                .onValueChange((cb, val) -> {
                    config.offhand.affectItem = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(affectItemBox);

        Checkbox affectArmBox = Checkbox.builder(Component.literal("Affect Arm"), this.font)
                .pos(rightCol, armItemY + rowHeight)
                .selected(config.offhand.affectArm)
                .tooltip(Tooltip.create(Component.literal("Applies the position settings to your empty hand.")))
                .onValueChange((cb, val) -> {
                    config.offhand.affectArm = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(affectArmBox);

        Checkbox rotlessDrinkBox = Checkbox.builder(Component.literal("Rotless Drink"), this.font)
                .pos(rightCol, armItemY + (rowHeight * 2))
                .selected(config.offhand.rotationlessDrink)
                .tooltip(Tooltip.create(Component.literal("Prevents potions from rotating towards your screen when drinking.")))
                .onValueChange((cb, val) -> {
                    config.offhand.rotationlessDrink = val;
                    ConfigManager.save();
                }).build();
        addRenderableWidget(rotlessDrinkBox);
    }

    private void initPresetsTab(int centerX, int y) {
        int inputWidth = 150;
        int saveBtnWidth = 70;
        int clipBtnWidth = 55;
        int gap = 5;
        int totalWidth = inputWidth + gap + saveBtnWidth + gap + clipBtnWidth + gap + clipBtnWidth;
        int startX = centerX - (totalWidth / 2);

        presetInput = new EditBox(this.font, startX, y, inputWidth, 20, Component.literal("Preset Name"));
        presetInput.setHint(Component.literal("Preset name..."));
        addRenderableWidget(presetInput);

        addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
            String name = presetInput.getValue().trim();
            if (!name.isEmpty()) {
                PresetManager.savePreset(name);
                presetInput.setValue("");
                init();
            }
        }).bounds(startX + inputWidth + gap, y, saveBtnWidth, 20).build());

        // Clipboard Export / Import buttons
        int clipExportX = startX + inputWidth + gap + saveBtnWidth + gap;
        addRenderableWidget(Button.builder(Component.literal("Copy"), b -> {
            PresetManager.exportToClipboard(Minecraft.getInstance());
        }).bounds(clipExportX, y, clipBtnWidth, 20)
                .tooltip(Tooltip.create(Component.literal("Copies the current setup to clipboard.")))
                .build());

        addRenderableWidget(Button.builder(Component.literal("Paste"), b -> {
            if (PresetManager.importFromClipboard(Minecraft.getInstance())) {
                init();
            }
        }).bounds(clipExportX + clipBtnWidth + gap, y, clipBtnWidth, 20)
                .tooltip(Tooltip.create(Component.literal("Imports and applies preset from clipboard.")))
                .build());

        // Presets list
        List<String> presets = PresetManager.getPresetNames();
        int listY = y + 32;

        if (presets.isEmpty()) {
            return;
        }

        int maxVisible = 5;
        for (int i = 0; i < Math.min(presets.size(), maxVisible); i++) {
            String preset = presets.get(i);
            int rowY = listY + i * 24;

            int nameWidth = 150;
            int btnW = 55;
            int rowStartX = centerX - ((nameWidth + (btnW * 2) + 10) / 2);

            addRenderableWidget(Button.builder(Component.literal(preset), b -> {})
                    .bounds(rowStartX, rowY, nameWidth, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Load"), b -> {
                PresetManager.loadPreset(preset);
                init();
            }).bounds(rowStartX + nameWidth + 5, rowY, btnW, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
                PresetManager.deletePreset(preset);
                init();
            }).bounds(rowStartX + nameWidth + 5 + btnW + 5, rowY, btnW, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        int centerX = this.width / 2;

        // Subtle header title
        graphics.centeredText(this.font, "§6§lCustom Hand Model §7Configuration", centerX, 10, 0xFFFFFF);

        // Subtle separator below navigation tabs
        graphics.fill(centerX - 180, 52, centerX + 180, 53, 0x33FFFFFF);

        // Draw clean, subtle translucent background cards behind the setting columns
        int colWidth = 178;
        int gap = 14;
        int leftCol = centerX - colWidth - (gap / 2);
        int rightCol = centerX + (gap / 2);

        HandModelConfig config = ConfigManager.get();

        if (currentTab == Tab.POSITION || currentTab == Tab.ANIMATIONS || currentTab == Tab.OFFHAND) {
            int cardTop = 60;
            int cardHeight;
            if (currentTab == Tab.ANIMATIONS) {
                cardHeight = 152;
            } else if (currentTab == Tab.POSITION) {
                cardHeight = 130;
            } else {
                cardHeight = config.offhand.mirrorMainHand ? 130 : 152;
            }

            // Left panel card (dark subtle translucent panel with fine border)
            graphics.fill(leftCol - 6, cardTop, leftCol + colWidth + 6, cardTop + cardHeight, 0x44000000);
            graphics.fill(leftCol - 6, cardTop, leftCol + colWidth + 6, cardTop + 1, 0x33FFFFFF);

            // Right panel card
            graphics.fill(rightCol - 6, cardTop, rightCol + colWidth + 6, cardTop + cardHeight, 0x44000000);
            graphics.fill(rightCol - 6, cardTop, rightCol + colWidth + 6, cardTop + 1, 0x33FFFFFF);
        } else if (currentTab == Tab.PRESETS) {
            int cardTop = 58;
            int cardWidth = 350;
            int cardLeft = centerX - (cardWidth / 2);
            graphics.fill(cardLeft, cardTop, cardLeft + cardWidth, cardTop + 160, 0x44000000);
            graphics.fill(cardLeft, cardTop, cardLeft + cardWidth, cardTop + 1, 0x33FFFFFF);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        // Render sleek translucent background to allow live preview of hands behind the UI
        extractTransparentBackground(graphics);
    }

    @Override
    public void onClose() {
        ConfigManager.save();
        Minecraft.getInstance().gui.setScreen(parent);
    }
}
