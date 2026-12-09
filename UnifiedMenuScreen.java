package dev.clientmod.gui;

import dev.clientmod.ClientMod;
import dev.clientmod.ModRuntime;
import dev.clientmod.UiConfig;
import dev.clientmod.friendinv.InvCache;
import dev.clientmod.glow.GlowConfig;
import dev.clientmod.headgear.HeadGearConfig;
import dev.clientmod.headgear.WaterCounter;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Единое меню настроек в тёмном современном стиле (соотношение 1 : 4).
 * Слева: названия модов + снизу ник и скин игрока.
 * Справа: настройки выбранного мода или настройки меню (цвет, размер, отключение мода до перезахода).
 */
public class UnifiedMenuScreen extends Screen {

    private enum Tab {
        DYNAMIC_FPS("Dynamic FPS"),
        FRIEND_INV("FriendInv"),
        HEAD_GEAR("HeadGear"),
        PROFILE("Профиль");

        final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    private interface ClickAction {
        void run();
    }

    private record HitZone(int x, int y, int w, int h, ClickAction action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final Screen parent;
    private Tab activeTab = Tab.DYNAMIC_FPS;

    // Виртуальные размеры базового окна (масштабируются через UiConfig.menuScale)
    private static final int BASE_W = 540;
    private static final int BASE_H = 330;

    private final List<HitZone> hitZones = new ArrayList<>();

    // Состояния прокрутки / страниц
    private int glowPage = 0;
    private int friendSubTab = 0; // 0 = За кем наблюдаю, 1 = Кому разрешено
    private boolean confirmSelfDestruct = false;

    // Поля ввода (нативные TextFieldWidget, позиционируются в экранных координатах с учётом масштаба)
    private TextFieldWidget inputField;
    private String savedInputText = "";

    public UnifiedMenuScreen(Screen parent) {
        super(Text.literal("ClientMod Menu"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (ModRuntime.isDisabled()) {
            close();
            return;
        }
        rebuildInputField();
    }

    private void rebuildInputField() {
        if (inputField != null) {
            savedInputText = inputField.getText();
            remove(inputField);
            inputField = null;
        }

        boolean needsInput = (activeTab == Tab.DYNAMIC_FPS) || (activeTab == Tab.FRIEND_INV);
        if (!needsInput) return;

        float scale = effectiveScale();
        int panelW = Math.round(BASE_W * scale);
        int panelH = Math.round(BASE_H * scale);
        int panelX = (this.width - panelW) / 2;
        int panelY = (this.height - panelH) / 2;

        int sidebarW = panelW / 5; // 1 : 4
        int rightX = panelX + sidebarW;
        int rightW = panelW - sidebarW;

        int pad = Math.round(14 * scale);
        int btnW = Math.round(78 * scale);
        int fieldW = rightW - pad * 2 - btnW - Math.round(6 * scale);
        int fieldH = Math.round(20 * scale);
        int fieldX = rightX + pad;
        int fieldY = activeTab == Tab.DYNAMIC_FPS
                ? panelY + panelH - pad - fieldH
                : panelY + Math.round(86 * scale);

        String placeholder = activeTab == Tab.DYNAMIC_FPS
                ? "Точное название предмета..."
                : (friendSubTab == 0 ? "Ник друга для наблюдения..." : "Ник друга для доступа...");

        inputField = new TextFieldWidget(this.textRenderer, fieldX, fieldY, fieldW, fieldH, Text.literal(placeholder));
        inputField.setMaxLength(64);
        inputField.setPlaceholder(Text.literal(placeholder));
        inputField.setText(savedInputText);
        addDrawableChild(inputField);
    }

    private float effectiveScale() {
        float desired = UiConfig.get().menuScale;
        float maxW = (this.width - 20f) / BASE_W;
        float maxH = (this.height - 20f) / BASE_H;
        float clampMax = Math.max(0.6f, Math.min(1.4f, Math.min(maxW, maxH)));
        return Math.max(0.6f, Math.min(desired, clampMax));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (ModRuntime.isDisabled()) {
            close();
            return;
        }

        hitZones.clear();

        // Лёгкое затемнение фона
        ctx.fill(0, 0, this.width, this.height, 0x8807070B);

        float scale = effectiveScale();
        int scaledW = Math.round(BASE_W * scale);
        int scaledH = Math.round(BASE_H * scale);
        int originX = (this.width - scaledW) / 2;
        int originY = (this.height - scaledH) / 2;

        double vMouseX = (mouseX - originX) / scale;
        double vMouseY = (mouseY - originY) / scale;

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(originX, originY);
        ctx.getMatrices().scale(scale, scale);

        renderWindow(ctx, vMouseX, vMouseY);

        ctx.getMatrices().popMatrix();

        // Отрисовка нативного поля ввода поверх
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void renderWindow(DrawContext ctx, double mx, double my) {
        int accent = UiConfig.get().accent.argb;
        int accentDim = (accent & 0x00FFFFFF) | 0x2E000000;

        // Основной корпус окна (тёмный, как на скриншоте)
        drawRoundedBox(ctx, 0, 0, BASE_W, BASE_H, 0xF50E0E15, 0xFF232334);

        // Соотношение 1 : 4 (левая панель 108px, правая 432px)
        int leftW = BASE_W / 5; // 108
        int rightX = leftW;
        int rightW = BASE_W - leftW; // 432

        // Фон левой колонки
        ctx.fill(1, 1, leftW, BASE_H - 1, 0xFF11111A);
        ctx.fill(leftW, 1, leftW + 1, BASE_H - 1, 0xFF1E1E2D);

        // Заголовок-иконка сверху слева
        ctx.fill(14, 16, 17, 26, accent);
        ctx.fill(19, 13, 22, 26, accent);
        ctx.drawText(this.textRenderer, "MODS", 28, 16, 0xFF8E8EA8, false);

        // Список модов слева (просто названия)
        Tab[] modTabs = {Tab.DYNAMIC_FPS, Tab.FRIEND_INV, Tab.HEAD_GEAR};
        int navY = 42;
        for (Tab tab : modTabs) {
            boolean selected = (activeTab == tab);
            int itemX = 8;
            int itemW = leftW - 16;
            int itemH = 26;
            boolean hovered = mx >= itemX && mx < itemX + itemW && my >= navY && my < navY + itemH;

            if (selected) {
                drawRoundedBox(ctx, itemX, navY, itemW, itemH, accentDim, accent);
                ctx.fill(itemX, navY + 5, itemX + 2, navY + itemH - 5, accent);
            } else if (hovered) {
                drawRoundedBox(ctx, itemX, navY, itemW, itemH, 0xFF181824, 0xFF252536);
            }

            int textColor = selected ? 0xFFFFFFFF : (hovered ? 0xFFD0D0E4 : 0xFF8A8AA4);
            ctx.drawText(this.textRenderer, tab.title, itemX + 9, navY + 9, textColor, false);

            final Tab targetTab = tab;
            hitZones.add(new HitZone(itemX, navY, itemW, itemH, () -> {
                activeTab = targetTab;
                confirmSelfDestruct = false;
                savedInputText = "";
                rebuildInputField();
            }));

            navY += 32;
        }

        // В самом низу левой панели — ник игрока и его скин
        int profileH = 38;
        int profileX = 6;
        int profileY = BASE_H - profileH - 6;
        int profileW = leftW - 12;
        boolean profileSelected = (activeTab == Tab.PROFILE);
        boolean profileHover = mx >= profileX && mx < profileX + profileW && my >= profileY && my < profileY + profileH;

        ctx.fill(8, profileY - 5, leftW - 8, profileY - 4, 0xFF1E1E2D);
        drawRoundedBox(ctx, profileX, profileY, profileW, profileH,
                profileSelected ? accentDim : (profileHover ? 0xFF1B1B28 : 0xFF151520),
                profileSelected ? accent : 0xFF242436);

        // Скин игрока (голова)
        SkinTextures skin = getPlayerSkin();
        int headX = profileX + 6;
        int headY = profileY + 9;
        PlayerSkinDrawer.draw(ctx, skin, headX, headY, 20);
        // Зелёный индикатор статуса (как в правом верхнем углу скриншота)
        ctx.fill(headX + 15, headY + 15, headX + 21, headY + 21, 0xFF0E0E15);
        ctx.fill(headX + 16, headY + 16, headX + 20, headY + 20, 0xFF2EE66B);

        // Ник игрока (обрезаем, если длинный, чтобы аккуратно влезал в 1:4 колонку)
        String nick = getPlayerNick();
        String shortNick = this.textRenderer.plainSubstrByWidth(nick, profileW - 34);
        ctx.drawText(this.textRenderer, shortNick, headX + 24, profileY + 10, 0xFFFFFFFF, false);
        ctx.drawText(this.textRenderer, "Меню", headX + 24, profileY + 21,
                profileSelected ? accent : 0xFF7D7D96, false);

        hitZones.add(new HitZone(profileX, profileY, profileW, profileH, () -> {
            activeTab = Tab.PROFILE;
            confirmSelfDestruct = false;
            savedInputText = "";
            rebuildInputField();
        }));

        // Правая область (4 / 5 ширины)
        switch (activeTab) {
            case DYNAMIC_FPS -> renderDynamicFpsTab(ctx, rightX, rightW, mx, my, accent);
            case FRIEND_INV -> renderFriendInvTab(ctx, rightX, rightW, mx, my, accent);
            case HEAD_GEAR -> renderHeadGearTab(ctx, rightX, rightW, mx, my, accent);
            case PROFILE -> renderProfileTab(ctx, rightX, rightW, mx, my, accent);
        }
    }

    // ==================== ВКЛАДКА 1: DYNAMIC FPS (ПОДСВЕТКА ПРЕДМЕТОВ) ====================
    private void renderDynamicFpsTab(DrawContext ctx, int rx, int rw, double mx, double my, int accent) {
        GlowConfig cfg = ClientMod.GLOW_MANAGER.getConfig();
        int pad = 14;
        int contentW = rw - pad * 2;
        int halfW = (contentW - 8) / 2;

        // Верхняя строка: заголовок + 2 карточки (Вкл/Выкл и Цвет свечения)
        ctx.drawText(this.textRenderer, "Dynamic FPS — Подсветка предметов", rx + pad, 14, 0xFFFFFFFF, true);

        int topCardY = 30;
        drawToggleCard(ctx, rx + pad, topCardY, halfW, 28, "Подсветка предметов", cfg.enabled, mx, my, accent, () -> {
            cfg.enabled = !cfg.enabled;
            cfg.save();
            if (!cfg.enabled && client != null && client.world != null) {
                ClientMod.GLOW_MANAGER.releaseAll(client.world);
            }
        });

        Formatting curColor = cfg.getColor();
        int previewColor = curColor.getColorValue() != null ? (0xFF000000 | curColor.getColorValue()) : 0xFFFFFFFF;
        drawActionCard(ctx, rx + pad + halfW + 8, topCardY, halfW, 28,
                "Цвет: " + curColor.getName().toUpperCase(Locale.ROOT), previewColor, mx, my, () -> {
                    cfg.colorName = nextFormattingColor(curColor).name();
                    cfg.save();
                    ClientMod.GLOW_MANAGER.invalidateColor();
                });

        // Список предметов (сетка 2 колонки, 7 строк = 14 предметов на страницу)
        int listTop = 66;
        int rows = 7;
        int cols = 2;
        int perPage = rows * cols;
        int maxPage = Math.max(0, (cfg.itemNames.size() - 1) / perPage);
        if (glowPage > maxPage) glowPage = maxPage;

        int start = glowPage * perPage;
        int end = Math.min(cfg.itemNames.size(), start + perPage);

        if (cfg.itemNames.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, "Список предметов пуст", rx + rw / 2, listTop + 60, 0xFF777790);
        } else {
            for (int i = start; i < end; i++) {
                int local = i - start;
                int col = local % cols;
                int row = local / cols;
                int cx = rx + pad + col * (halfW + 8);
                int cy = listTop + row * 26;

                drawRoundedBox(ctx, cx, cy, halfW, 22, 0xFF161622, 0xFF232333);
                String name = this.textRenderer.plainSubstrByWidth(cfg.itemNames.get(i), halfW - 30);
                ctx.drawText(this.textRenderer, name, cx + 8, cy + 7, 0xFFE6E6F5, false);

                // Кнопка удаления X
                int delX = cx + halfW - 20;
                int delY = cy + 3;
                boolean delHover = mx >= delX && mx < delX + 16 && my >= delY && my < delY + 16;
                drawRoundedBox(ctx, delX, delY, 16, 16, delHover ? 0xFF5A2230 : 0xFF242434, 0xFF343448);
                ctx.drawCenteredTextWithShadow(this.textRenderer, "×", delX + 8, delY + 4, delHover ? 0xFFFF6B81 : 0xFF9A9AB2);

                final int removeIdx = i;
                hitZones.add(new HitZone(delX, delY, 16, 16, () -> {
                    if (removeIdx >= 0 && removeIdx < cfg.itemNames.size()) {
                        cfg.itemNames.remove(removeIdx);
                        cfg.save();
                    }
                }));
            }
        }

        // Пагинация + кнопка сброса списка
        int pagerY = listTop + rows * 26 + 4;
        drawSmallButton(ctx, rx + pad, pagerY, 24, 18, "<", mx, my, () -> {
            if (glowPage > 0) glowPage--;
        });
        ctx.drawText(this.textRenderer, "Стр. " + (glowPage + 1) + "/" + (maxPage + 1),
                rx + pad + 30, pagerY + 5, 0xFF9A9AB5, false);
        drawSmallButton(ctx, rx + pad + 82, pagerY, 24, 18, ">", mx, my, () -> {
            if (glowPage < maxPage) glowPage++;
        });

        drawSmallButton(ctx, rx + rw - pad - 115, pagerY, 115, 18, "Стандартный список", mx, my, () -> {
            GlowConfig def = GlowConfig.defaultConfig();
            cfg.itemNames = new ArrayList<>(def.itemNames);
            cfg.save();
            glowPage = 0;
        });

        // Нижняя кнопка "Добавить" рядом с TextFieldWidget
        int btnW = 78;
        int btnH = 20;
        int btnX = rx + rw - pad - btnW;
        int btnY = BASE_H - pad - btnH;
        drawAccentButton(ctx, btnX, btnY, btnW, btnH, "Добавить", accent, mx, my, () -> {
            if (inputField != null) {
                String text = inputField.getText().trim();
                if (!text.isEmpty() && !cfg.itemNames.contains(text)) {
                    cfg.itemNames.add(text);
                    cfg.save();
                    glowPage = Math.max(0, (cfg.itemNames.size() - 1) / perPage);
                }
                inputField.setText("");
                savedInputText = "";
            }
        });
    }

    // ==================== ВКЛАДКА 2: FRIENDINV ====================
    private void renderFriendInvTab(DrawContext ctx, int rx, int rw, double mx, double my, int accent) {
        int pad = 14;
        int contentW = rw - pad * 2;
        int halfW = (contentW - 8) / 2;

        ctx.drawText(this.textRenderer, "FriendInv — Инвентарь и экипировка друзей", rx + pad, 14, 0xFFFFFFFF, true);

        // Верхние 2 переключателя (как карточки на скриншоте)
        int topY = 30;
        drawToggleCard(ctx, rx + pad, topY, halfW, 28, "Панель в меню паузы (Esc)",
                ClientMod.FRIENDS.isEnabled(), mx, my, accent, () -> ClientMod.FRIENDS.toggle());

        drawToggleCard(ctx, rx + pad + halfW + 8, topY, halfW, 28, "Лента смены брони в чате",
                ClientMod.FRIEND_EVENTS, mx, my, accent, () -> ClientMod.FRIEND_EVENTS = !ClientMod.FRIEND_EVENTS);

        // Переключатель подвкладок: [Наблюдаю за друзьями] | [Мой инвентарь доступен]
        int subY = 64;
        drawTabPill(ctx, rx + pad, subY, halfW, 18,
                "Наблюдаю за (" + ClientMod.FRIENDS.names().size() + ")",
                friendSubTab == 0, accent, mx, my, () -> {
                    friendSubTab = 0;
                    savedInputText = "";
                    rebuildInputField();
                });
        drawTabPill(ctx, rx + pad + halfW + 8, subY, halfW, 18,
                "Разрешён доступ (" + ClientMod.SHARE.names().size() + ")",
                friendSubTab == 1, accent, mx, my, () -> {
                    friendSubTab = 1;
                    savedInputText = "";
                    rebuildInputField();
                });

        // Кнопка добавления ника справа от TextFieldWidget (y = 86)
        int btnW = 78;
        int addX = rx + rw - pad - btnW;
        int addY = 86;
        drawAccentButton(ctx, addX, addY, btnW, 20, friendSubTab == 0 ? "Добавить" : "Разрешить", accent, mx, my, () -> {
            if (inputField != null) {
                String nick = inputField.getText().trim();
                if (!nick.isEmpty()) {
                    if (friendSubTab == 0) {
                        ClientMod.FRIENDS.add(nick);
                    } else {
                        ClientMod.SHARE.add(nick);
                        ClientMod.sendShareList();
                    }
                }
                inputField.setText("");
                savedInputText = "";
            }
        });

        // Список ников
        List<String> list = friendSubTab == 0 ? ClientMod.FRIENDS.names() : ClientMod.SHARE.names();
        int listY = 114;

        if (list.isEmpty()) {
            String emptyMsg = friendSubTab == 0
                    ? "Список наблюдения пуст. Введите ник друга выше."
                    : "Никому не разрешён просмотр вашего инвентаря.";
            ctx.drawCenteredTextWithShadow(this.textRenderer, emptyMsg, rx + rw / 2, listY + 60, 0xFF777790);
        } else {
            int maxShow = Math.min(list.size(), 12);
            for (int i = 0; i < maxShow; i++) {
                int col = i % 2;
                int row = i / 2;
                int cx = rx + pad + col * (halfW + 8);
                int cy = listY + row * 28;
                String nick = list.get(i);

                drawRoundedBox(ctx, cx, cy, halfW, 24, 0xFF161622, 0xFF232333);
                ctx.drawText(this.textRenderer, nick, cx + 8, cy + 8, 0xFFFFFFFF, false);

                if (friendSubTab == 0) {
                    // Кнопка "В чат" для вывода инвентаря в чат
                    int chatX = cx + halfW - 56;
                    int chatY = cy + 4;
                    drawSmallButton(ctx, chatX, chatY, 34, 16, "Чат", mx, my, () -> InvCache.requestAndPrint(nick));
                }

                int delX = cx + halfW - 20;
                int delY = cy + 4;
                boolean delHover = mx >= delX && mx < delX + 16 && my >= delY && my < delY + 16;
                drawRoundedBox(ctx, delX, delY, 16, 16, delHover ? 0xFF5A2230 : 0xFF242434, 0xFF343448);
                ctx.drawCenteredTextWithShadow(this.textRenderer, "×", delX + 8, delY + 4, delHover ? 0xFFFF6B81 : 0xFF9A9AB2);

                hitZones.add(new HitZone(delX, delY, 16, 16, () -> {
                    if (friendSubTab == 0) {
                        ClientMod.FRIENDS.remove(nick);
                    } else {
                        ClientMod.SHARE.remove(nick);
                        ClientMod.sendShareList();
                    }
                }));
            }
        }

        // Подсказка снизу
        String statusText = InvCache.serverHasMod()
                ? "Сервер поддерживает FriendInv (доступен полный инвентарь)"
                : "Режим без серверного мода (отображается броня и предметы в руках)";
        ctx.drawText(this.textRenderer, statusText, rx + pad, BASE_H - 18, 0xFF70708A, false);
    }

    // ==================== ВКЛАДКА 3: HEADGEAR ====================
    private void renderHeadGearTab(DrawContext ctx, int rx, int rw, double mx, double my, int accent) {
        HeadGearConfig c = HeadGearConfig.get();
        int pad = 14;
        int contentW = rw - pad * 2;
        int halfW = (contentW - 8) / 2;

        ctx.drawText(this.textRenderer, "HeadGear — Экипировка над головой и счётчик воды", rx + pad, 14, 0xFFFFFFFF, true);

        int startY = 30;
        int rowH = 31;

        // 16 настроек в 2 колонки x 8 строк (точно как сетка модулей на скриншоте)
        drawToggleCard(ctx, colX(rx, pad, halfW, 0), startY + 0 * rowH, halfW, 27,
                "Мод HeadGear", c.enabled, mx, my, accent, () -> { c.enabled = !c.enabled; HeadGearConfig.save(); });

        drawActionCard(ctx, colX(rx, pad, halfW, 1), startY + 0 * rowH, halfW, 27,
                "Прочность: " + c.durability.label, accent, mx, my, () -> {
                    HeadGearConfig.Durability[] all = HeadGearConfig.Durability.values();
                    c.durability = all[(c.durability.ordinal() + 1) % all.length];
                    HeadGearConfig.save();
                });

        drawStepperCard(ctx, colX(rx, pad, halfW, 0), startY + 1 * rowH, halfW, 27,
                String.format(Locale.ROOT, "Размер: %.1f", c.scale), mx, my,
                () -> { c.scale = round1(Math.max(0.5f, c.scale - 0.1f)); HeadGearConfig.save(); },
                () -> { c.scale = round1(Math.min(3.0f, c.scale + 0.1f)); HeadGearConfig.save(); });

        drawStepperCard(ctx, colX(rx, pad, halfW, 1), startY + 1 * rowH, halfW, 27,
                String.format(Locale.ROOT, "Высота: %.1f", c.height), mx, my,
                () -> { c.height = round1(Math.max(0.2f, c.height - 0.1f)); HeadGearConfig.save(); },
                () -> { c.height = round1(Math.min(2.0f, c.height + 0.1f)); HeadGearConfig.save(); });

        drawStepperCard(ctx, colX(rx, pad, halfW, 0), startY + 2 * rowH, halfW, 27,
                "Дальность: " + c.maxDistance, mx, my,
                () -> { c.maxDistance = Math.max(8, c.maxDistance - 8); HeadGearConfig.save(); },
                () -> { c.maxDistance = Math.min(128, c.maxDistance + 8); HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 1), startY + 2 * rowH, halfW, 27,
                "Уменьшать вдали", c.shrinkWithDistance, mx, my, accent, () -> { c.shrinkWithDistance = !c.shrinkWithDistance; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 0), startY + 3 * rowH, halfW, 27,
                "Правая рука", c.mainHand, mx, my, accent, () -> { c.mainHand = !c.mainHand; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 1), startY + 3 * rowH, halfW, 27,
                "Левая рука", c.offHand, mx, my, accent, () -> { c.offHand = !c.offHand; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 0), startY + 4 * rowH, halfW, 27,
                "Броня", c.armor, mx, my, accent, () -> { c.armor = !c.armor; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 1), startY + 4 * rowH, halfW, 27,
                "Название предмета", c.itemName, mx, my, accent, () -> { c.itemName = !c.itemName; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 0), startY + 5 * rowH, halfW, 27,
                "Количество", c.itemCount, mx, my, accent, () -> { c.itemCount = !c.itemCount; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 1), startY + 5 * rowH, halfW, 27,
                "Фон панели", c.background, mx, my, accent, () -> { c.background = !c.background; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 0), startY + 6 * rowH, halfW, 27,
                "Над собой (F5)", c.showSelf, mx, my, accent, () -> { c.showSelf = !c.showSelf; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 1), startY + 6 * rowH, halfW, 27,
                "Вода над головой", c.waterAbove, mx, my, accent, () -> { c.waterAbove = !c.waterAbove; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 0), startY + 7 * rowH, halfW, 27,
                "Вода на экране", c.waterHud, mx, my, accent, () -> { c.waterHud = !c.waterHud; HeadGearConfig.save(); });

        drawToggleCard(ctx, colX(rx, pad, halfW, 1), startY + 7 * rowH, halfW, 27,
                "Вода: угадывать", c.waterGuessNearest, mx, my, accent, () -> { c.waterGuessNearest = !c.waterGuessNearest; HeadGearConfig.save(); });

        // Кнопка сброса счётчика воды в самом низу
        int bottomY = BASE_H - 32;
        ctx.drawText(this.textRenderer, "Всего забрано воды: " + WaterCounter.total(), rx + pad, bottomY + 6, 0xFF55CCFF, false);
        drawSmallButton(ctx, rx + rw - pad - 150, bottomY, 150, 20, "Сбросить счётчик воды", mx, my, WaterCounter::reset);
    }

    // ==================== ВКЛАДКА 4: ПРОФИЛЬ И НАСТРОЙКИ МЕНЮ ====================
    private void renderProfileTab(DrawContext ctx, int rx, int rw, double mx, double my, int accent) {
        UiConfig ui = UiConfig.get();
        int pad = 16;
        int contentW = rw - pad * 2;

        ctx.drawText(this.textRenderer, "Профиль игрока и настройки меню", rx + pad, 14, 0xFFFFFFFF, true);

        // Карточка игрока
        int cardY = 34;
        drawRoundedBox(ctx, rx + pad, cardY, contentW, 48, 0xFF161622, 0xFF252538);
        PlayerSkinDrawer.draw(ctx, getPlayerSkin(), rx + pad + 10, cardY + 8, 32);
        ctx.drawText(this.textRenderer, getPlayerNick(), rx + pad + 52, cardY + 12, 0xFFFFFFFF, true);
        ctx.drawText(this.textRenderer, "Статус: Мод активен (Alt + O)", rx + pad + 52, cardY + 26, 0xFF2EE66B, false);

        // Настройка 1: Цвет меню (палитра пресетов)
        int colorY = 94;
        drawRoundedBox(ctx, rx + pad, colorY, contentW, 66, 0xFF161622, 0xFF252538);
        ctx.drawText(this.textRenderer, "Цвет акцента меню: " + ui.accent.label, rx + pad + 12, colorY + 10, 0xFFFFFFFF, false);

        UiConfig.AccentPreset[] presets = UiConfig.AccentPreset.values();
        int swatchSize = 24;
        int gap = 10;
        for (int i = 0; i < presets.length; i++) {
            UiConfig.AccentPreset p = presets[i];
            int sx = rx + pad + 12 + i * (swatchSize + gap);
            int sy = colorY + 28;
            boolean sel = (ui.accent == p);
            boolean hov = mx >= sx && mx < sx + swatchSize && my >= sy && my < sy + swatchSize;

            drawRoundedBox(ctx, sx, sy, swatchSize, swatchSize, p.argb,
                    sel ? 0xFFFFFFFF : (hov ? 0xFFAAAAAA : 0xFF2A2A3C));
            if (sel) {
                ctx.drawCenteredTextWithShadow(this.textRenderer, "✓", sx + swatchSize / 2, sy + 8, 0xFF000000);
            }
            hitZones.add(new HitZone(sx, sy, swatchSize, swatchSize, () -> {
                ui.accent = p;
                UiConfig.save();
            }));
        }

        // Настройка 2: Размер меню
        int sizeY = 172;
        drawRoundedBox(ctx, rx + pad, sizeY, contentW, 44, 0xFF161622, 0xFF252538);
        ctx.drawText(this.textRenderer, "Размер меню", rx + pad + 12, sizeY + 12, 0xFFFFFFFF, false);
        ctx.drawText(this.textRenderer, "Масштаб интерфейса (70% — 130%)", rx + pad + 12, sizeY + 24, 0xFF80809A, false);

        int ctrlX = rx + rw - pad - 110;
        int ctrlY = sizeY + 11;
        drawSmallButton(ctx, ctrlX, ctrlY, 24, 22, "-", mx, my, () -> {
            ui.menuScale = round2(Math.max(0.70f, ui.menuScale - 0.05f));
            UiConfig.save();
            rebuildInputField();
        });
        ctx.drawCenteredTextWithShadow(this.textRenderer,
                Math.round(ui.menuScale * 100) + "%", ctrlX + 49, ctrlY + 7, 0xFFFFFFFF);
        drawSmallButton(ctx, ctrlX + 74, ctrlY, 24, 22, "+", mx, my, () -> {
            ui.menuScale = round2(Math.min(1.30f, ui.menuScale + 0.05f));
            UiConfig.save();
            rebuildInputField();
        });

        // Настройка 3: Кнопка полного отключения мода до перезахода в игру
        int dangerY = 230;
        drawRoundedBox(ctx, rx + pad, dangerY, contentW, 74, 0xFF1E131A, 0xFF542434);
        ctx.drawText(this.textRenderer, "Полное отключение мода (до перезахода)", rx + pad + 12, dangerY + 10, 0xFFFF6B81, true);
        ctx.drawText(this.textRenderer, "Выключает все функции и блокирует открытие меню", rx + pad + 12, dangerY + 24, 0xFFB0909A, false);
        ctx.drawText(this.textRenderer, "до следующего запуска Minecraft.", rx + pad + 12, dangerY + 35, 0xFFB0909A, false);

        int killBtnW = 190;
        int killBtnX = rx + pad + 12;
        int killBtnY = dangerY + 48;
        boolean killHover = mx >= killBtnX && mx < killBtnX + killBtnW && my >= killBtnY && my < killBtnY + 20;
        int killBg = confirmSelfDestruct
                ? (killHover ? 0xFFFF1744 : 0xFFD50000)
                : (killHover ? 0xFF6E2235 : 0xFF4A1826);
        drawRoundedBox(ctx, killBtnX, killBtnY, killBtnW, 20, killBg, 0xFFFF5252);
        String killLabel = confirmSelfDestruct ? "Нажмите ещё раз для отключения" : "Отключить мод";
        ctx.drawCenteredTextWithShadow(this.textRenderer, killLabel, killBtnX + killBtnW / 2, killBtnY + 6, 0xFFFFFFFF);

        hitZones.add(new HitZone(killBtnX, killBtnY, killBtnW, 20, () -> {
            if (!confirmSelfDestruct) {
                confirmSelfDestruct = true;
            } else {
                ModRuntime.disableUntilRestart(this.client);
            }
        }));
    }

    // ==================== UI-КОМПОНЕНТЫ В СТИЛЕ СКРИНШОТА ====================

    private void drawToggleCard(DrawContext ctx, int x, int y, int w, int h, String label, boolean state,
                                double mx, double my, int accent, ClickAction onClick) {
        boolean hovered = mx >= x && mx < x + w && my >= y && my < y + h;
        drawRoundedBox(ctx, x, y, w, h, hovered ? 0xFF1C1C2A : 0xFF161622, 0xFF232334);

        String trimmed = this.textRenderer.plainSubstrByWidth(label, w - 46);
        ctx.drawText(this.textRenderer, trimmed, x + 10, y + (h - 8) / 2,
                state ? 0xFFFFFFFF : 0xFF8A8AA4, false);

        // Переключатель-пилюля справа (как на приложенном фото)
        int swW = 24;
        int swH = 12;
        int swX = x + w - swW - 10;
        int swY = y + (h - swH) / 2;
        drawRoundedBox(ctx, swX, swY, swW, swH, state ? accent : 0xFF2B2B3D, state ? accent : 0xFF3A3A50);
        int knobX = state ? (swX + swW - 10) : (swX + 2);
        ctx.fill(knobX, swY + 2, knobX + 8, swY + swH - 2, state ? 0xFFFFFFFF : 0xFF8A8AA4);

        hitZones.add(new HitZone(x, y, w, h, onClick));
    }

    private void drawActionCard(DrawContext ctx, int x, int y, int w, int h, String label, int badgeColor,
                                double mx, double my, ClickAction onClick) {
        boolean hovered = mx >= x && mx < x + w && my >= y && my < y + h;
        drawRoundedBox(ctx, x, y, w, h, hovered ? 0xFF1C1C2A : 0xFF161622, 0xFF232334);

        String trimmed = this.textRenderer.plainSubstrByWidth(label, w - 28);
        ctx.drawText(this.textRenderer, trimmed, x + 10, y + (h - 8) / 2, 0xFFFFFFFF, false);

        int dotX = x + w - 18;
        int dotY = y + (h - 8) / 2;
        ctx.fill(dotX, dotY, dotX + 8, dotY + 8, badgeColor);

        hitZones.add(new HitZone(x, y, w, h, onClick));
    }

    private void drawStepperCard(DrawContext ctx, int x, int y, int w, int h, String label,
                                 double mx, double my, ClickAction onMinus, ClickAction onPlus) {
        drawRoundedBox(ctx, x, y, w, h, 0xFF161622, 0xFF232334);
        String trimmed = this.textRenderer.plainSubstrByWidth(label, w - 54);
        ctx.drawText(this.textRenderer, trimmed, x + 10, y + (h - 8) / 2, 0xFFFFFFFF, false);

        int btnSize = 16;
        int by = y + (h - btnSize) / 2;
        int minusX = x + w - 42;
        int plusX = x + w - 22;

        drawSmallButton(ctx, minusX, by, btnSize, btnSize, "-", mx, my, onMinus);
        drawSmallButton(ctx, plusX, by, btnSize, btnSize, "+", mx, my, onPlus);
    }

    private void drawSmallButton(DrawContext ctx, int x, int y, int w, int h, String text,
                                 double mx, double my, ClickAction onClick) {
        boolean hovered = mx >= x && mx < x + w && my >= y && my < y + h;
        drawRoundedBox(ctx, x, y, w, h, hovered ? 0xFF262638 : 0xFF1C1C2B, 0xFF2E2E44);
        ctx.drawCenteredTextWithShadow(this.textRenderer, text, x + w / 2, y + (h - 8) / 2, 0xFFE6E6F8);
        hitZones.add(new HitZone(x, y, w, h, onClick));
    }

    private void drawAccentButton(DrawContext ctx, int x, int y, int w, int h, String text, int accent,
                                  double mx, double my, ClickAction onClick) {
        boolean hovered = mx >= x && mx < x + w && my >= y && my < y + h;
        int fill = hovered ? lighten(accent, 0.15f) : accent;
        drawRoundedBox(ctx, x, y, w, h, fill, 0x44FFFFFF);
        ctx.drawCenteredTextWithShadow(this.textRenderer, text, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hitZones.add(new HitZone(x, y, w, h, onClick));
    }

    private void drawTabPill(DrawContext ctx, int x, int y, int w, int h, String text, boolean active, int accent,
                             double mx, double my, ClickAction onClick) {
        boolean hovered = mx >= x && mx < x + w && my >= y && my < y + h;
        int bg = active ? ((accent & 0x00FFFFFF) | 0x38000000) : (hovered ? 0xFF1D1D2C : 0xFF151520);
        int border = active ? accent : 0xFF252536;
        drawRoundedBox(ctx, x, y, w, h, bg, border);
        ctx.drawCenteredTextWithShadow(this.textRenderer, text, x + w / 2, y + (h - 8) / 2,
                active ? 0xFFFFFFFF : 0xFF9090AA);
        hitZones.add(new HitZone(x, y, w, h, onClick));
    }

    private static void drawRoundedBox(DrawContext ctx, int x, int y, int w, int h, int fill, int border) {
        // Аккуратный прямоугольник со срезанными углами 1px для современного UI-вида
        ctx.fill(x + 1, y, x + w - 1, y + h, fill);
        ctx.fill(x, y + 1, x + 1, y + h - 1, fill);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, fill);

        ctx.fill(x + 1, y, x + w - 1, y + 1, border);
        ctx.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        ctx.fill(x, y + 1, x + 1, y + h - 1, border);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    private static int lighten(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, Math.round(((argb >>> 16) & 0xFF) * (1f + factor)));
        int g = Math.min(255, Math.round(((argb >>> 8) & 0xFF) * (1f + factor)));
        int b = Math.min(255, Math.round((argb & 0xFF) * (1f + factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int colX(int rx, int pad, int halfW, int col) {
        return rx + pad + col * (halfW + 8);
    }

    private static float round1(float v) {
        return Math.round(v * 10f) / 10f;
    }

    private static float round2(float v) {
        return Math.round(v * 100f) / 100f;
    }

    private String getPlayerNick() {
        if (this.client != null) {
            if (this.client.player != null) {
                return this.client.player.getName().getString();
            }
            if (this.client.getSession() != null) {
                return this.client.getSession().getUsername();
            }
        }
        return "Player";
    }

    private SkinTextures getPlayerSkin() {
        if (this.client != null && this.client.player != null) {
            return this.client.player.getSkin();
        }
        UUID uuid = (this.client != null && this.client.getSession() != null && this.client.getSession().getUuidOrNull() != null)
                ? this.client.getSession().getUuidOrNull()
                : UUID.randomUUID();
        return DefaultSkinHelper.getSkinTextures(uuid);
    }

    private static Formatting nextFormattingColor(Formatting current) {
        Formatting[] colors = Arrays.stream(Formatting.values())
                .filter(Formatting::isColor)
                .toArray(Formatting[]::new);
        int idx = 0;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == current) {
                idx = i;
                break;
            }
        }
        return colors[(idx + 1) % colors.length];
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) {
            return true;
        }
        if (click.button() == 0) {
            float scale = effectiveScale();
            int scaledW = Math.round(BASE_W * scale);
            int scaledH = Math.round(BASE_H * scale);
            int originX = (this.width - scaledW) / 2;
            int originY = (this.height - scaledH) / 2;

            double vMouseX = (click.x() - originX) / scale;
            double vMouseY = (click.y() - originY) / scale;

            for (int i = hitZones.size() - 1; i >= 0; i--) {
                HitZone zone = hitZones.get(i);
                if (zone.contains(vMouseX, vMouseY)) {
                    zone.action().run();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (activeTab == Tab.DYNAMIC_FPS) {
            GlowConfig cfg = ClientMod.GLOW_MANAGER.getConfig();
            int maxPage = Math.max(0, (cfg.itemNames.size() - 1) / 14);
            if (verticalAmount < 0 && glowPage < maxPage) {
                glowPage++;
                return true;
            } else if (verticalAmount > 0 && glowPage > 0) {
                glowPage--;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (inputField != null && inputField.isFocused()) {
                String text = inputField.getText().trim();
                if (!text.isEmpty()) {
                    if (activeTab == Tab.DYNAMIC_FPS) {
                        GlowConfig cfg = ClientMod.GLOW_MANAGER.getConfig();
                        if (!cfg.itemNames.contains(text)) {
                            cfg.itemNames.add(text);
                            cfg.save();
                            glowPage = Math.max(0, (cfg.itemNames.size() - 1) / 14);
                        }
                    } else if (activeTab == Tab.FRIEND_INV) {
                        if (friendSubTab == 0) {
                            ClientMod.FRIENDS.add(text);
                        } else {
                            ClientMod.SHARE.add(text);
                            ClientMod.sendShareList();
                        }
                    }
                    inputField.setText("");
                    savedInputText = "";
                    return true;
                }
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
