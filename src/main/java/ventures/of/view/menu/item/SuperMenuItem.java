package ventures.of.view.menu.item;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.function.Function;

@Data
@NoArgsConstructor
public class SuperMenuItem extends MenuItemInterface {
    private DirectMenuItem[] settings;
    private int currentIndex = 0;

    public SuperMenuItem(String name, DirectMenuItem... settings) {
        this.name = ((e) -> name);
        this.settings = settings;
    }

    public DirectMenuItem getCurrentItem() {
        return settings[currentIndex];
    }

    public void incrementIndex(int change) {
        currentIndex = (currentIndex + change + settings.length) % settings.length;
    }

    public void resetIndex() {
        currentIndex = 0;
    }

    public int getItemCount() {
        return settings.length;
    }
}