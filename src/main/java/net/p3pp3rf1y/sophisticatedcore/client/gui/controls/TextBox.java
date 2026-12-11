package net.p3pp3rf1y.sophisticatedcore.client.gui.controls;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import com.mojang.blaze3d.platform.InputConstants;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

public class TextBox extends WidgetBase {
	private final EditBox editBox;
	private int textColor = 0xE0E0E0;
	private Consumer<String> responder;
	private boolean editable = true;
	@Nullable
	private String unfocusedEmptyHint = null;

	public TextBox(Position position, Dimension dimension) {
		super(position, dimension);
		editBox = new EditBox(minecraft.font, position.x(), position.y(), dimension.width(), dimension.height(), Component.empty());
	}

	@Override
	protected void renderBg(GuiGraphicsExtractor guiGraphics, Minecraft minecraft, int mouseX, int mouseY) {
		//noop
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTicks) {
		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		guiGraphics.nextStratum();
		editBox.extractRenderState(guiGraphics);
		if (editBox.getValue().isEmpty() && unfocusedEmptyHint != null && !editBox.isFocused()) {
			int x = editBox.getX() + editBox.getWidth() / 2 + 2/* editBox.isBordered() ? editBox.getX() + 4 : editBox.getX()*/;
			int y = editBox.isBordered() ? editBox.getY() + (editBox.getHeight() - 8) / 2 : editBox.getY();
			guiGraphics.centeredText(this.font, unfocusedEmptyHint, x, y, textColor);
		}
		poseStack.popMatrix();
	}

	@Override
	public void setFocused(boolean focused) {
		if (editBox.isFocused() != focused) {
			editBox.setFocused(focused);
		}
		super.setFocused(focused);
	}

	@Override
	public boolean capturesInput() {
		return editBox.capturesInput();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (!editBox.isFocused()) {
			return false;
		}
		editBox.keyPressed(event);
		if (key == InputConstants.KEY_RETURN) {
			onEnterPressed();
		}
		return key != InputConstants.KEY_ESCAPE;
	}

	protected void onEnterPressed() {
		//noop
	}

	public String getValue() {
		return editBox.getValue();
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		char codePoint = (char) event.codepoint();
		return editBox.charTyped(event);
	}

	@Override
	public void updateNarration(NarrationElementOutput narrationElementOutput) {
		editBox.updateNarration(narrationElementOutput);
	}

	public void setValue(String value) {
		editBox.setValue(value);
	}

	public void setValueWithoutNotification(String value) {
		editBox.setResponder(null);
		editBox.setValue(value);
		editBox.setResponder(responder);
	}

	public void setTextColor(int color) {
		textColor = color;
		editBox.setTextColor(color);
	}

	public void setTextColorUneditable(int color) {
		editBox.setTextColorUneditable(color);
	}

	public void setBordered(boolean bordered) {
		editBox.setBordered(bordered);

		if (!bordered) {
			editBox.setX(x + 1);
			editBox.setY(y + 1);
			editBox.setWidth(getWidth() - 6);
		} else {
			editBox.setX(x);
			editBox.setY(y);
			editBox.setWidth(getWidth());
		}
	}

	public void setMaxLength(int maxLength) {
		editBox.setMaxLength(maxLength);
	}

	public void setResponder(Consumer<String> responder) {
		this.responder = responder;
		editBox.setResponder(responder);
	}

	public void setEditable(boolean editable) {
		this.editable = editable;
		editBox.setEditable(editable);
	}

	public boolean isEditable() {
		return editable;
	}

	public void setUnfocusedEmptyHint(String hint) {
		this.unfocusedEmptyHint = hint;
	}

	@Override
	public void setPosition(Position position) {
		super.setPosition(position);
		editBox.setX(position.x());
		editBox.setY(position.y());
		setBordered(editBox.isBordered());
	}

	@Override
	protected void updateDimensions(int width, int height) {
		super.updateDimensions(width, height);
		editBox.setWidth(width);
		setBordered(editBox.isBordered());
	}
}