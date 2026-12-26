package local.coinbutton;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public class CoinButtonClient implements ClientModInitializer {
	private static final Identifier UP = Identifier.fromNamespaceAndPath("coinbutton", "textures/button.png");
	private static final Identifier DOWN = Identifier.fromNamespaceAndPath("coinbutton", "textures/button_pressed.png");
	private static final long COOLDOWN_MS = 1000;
	private static final long PRESS_MS = 150;
	private static final int SIZE = 32;

	private final Path file = FabricLoader.getInstance().getConfigDir().resolve("coinbutton.txt");
	private int coins;
	// Общее для всех экранов: переоткрытие меню не сбрасывает задержку
	private long lastClick;

	@Override
	public void onInitializeClient() {
		load();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!screen.getClass().getName().startsWith("gg.essential.gui.wardrobe.")) return;

			ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> draw(s, graphics, mouseX, mouseY));
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
				if (event.button() != 0 || !isOver(s, event.x(), event.y())) return true;
				click();
				return false; // клик не проходит дальше в меню
			});
		});
	}

	// Место стрелки на скриншоте: левая колонка под "Cosmetics"
	private static int buttonX(Screen s) { return Math.round(s.width * 0.122F) - SIZE / 2; }
	private static int buttonY(Screen s) { return Math.round(s.height * 0.60F) - SIZE / 2; }

	private static boolean isOver(Screen s, double x, double y) {
		int bx = buttonX(s), by = buttonY(s);
		return x >= bx && x < bx + SIZE && y >= by && y < by + SIZE;
	}

	private void click() {
		long now = System.currentTimeMillis();
		if (now - lastClick < COOLDOWN_MS) return;
		lastClick = now;
		coins++;
		save();
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	private void draw(Screen s, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		long since = System.currentTimeMillis() - lastClick;
		boolean pressed = since < PRESS_MS;
		int x = buttonX(s), y = buttonY(s);

		// Микроанимация: кнопка чуть сжимается и переключает текстуру
		float scale = pressed ? 0.88F : (isOver(s, mouseX, mouseY) && since >= COOLDOWN_MS ? 1.08F : 1.0F);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + SIZE / 2F, y + SIZE / 2F);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-SIZE / 2F, -SIZE / 2F);
		graphics.blit(RenderPipelines.GUI_TEXTURED, pressed ? DOWN : UP, 0, 0, 0, 0, SIZE, SIZE, SIZE, SIZE);
		graphics.pose().popMatrix();

		// Полоска перезарядки
		if (since < COOLDOWN_MS) {
			int filled = (int) (SIZE * since / COOLDOWN_MS);
			graphics.fill(x, y + SIZE + 2, x + SIZE, y + SIZE + 4, 0xFF333333);
			graphics.fill(x, y + SIZE + 2, x + filled, y + SIZE + 4, 0xFFE03030);
		}
		graphics.centeredText(Minecraft.getInstance().font, "Мои монеты: " + coins, x + SIZE / 2, y + SIZE + 8, 0xFFFFFFFF);
	}

	private void load() {
		try {
			if (Files.exists(file)) coins = Integer.parseInt(Files.readString(file).trim());
		} catch (IOException | NumberFormatException e) {
			coins = 0;
		}
	}

	private void save() {
		try {
			Files.writeString(file, Integer.toString(coins));
		} catch (IOException e) {
			System.err.println("[coinbutton] не удалось сохранить монеты: " + e);
		}
	}
}
