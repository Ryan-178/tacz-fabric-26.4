import com.tacz.guns.resource.CommonAssetsManager;
import com.tacz.guns.resource.pojo.AttachmentIndexPOJO;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import java.nio.file.Files;
import java.nio.file.Path;

/** 用真实的 GSON 解析一份配件索引，定位 Identifier 适配器是否生效。 */
public final class JsonCheck {
    public static void main(String[] args) throws Exception {
        String json = Files.readString(Path.of(
                "src/main/resources/resourcepacks/tacz_default_gun/data/tacz/index/attachments/grip_cqr.json"));
        try {
            AttachmentIndexPOJO pojo = CommonAssetsManager.GSON.fromJson(json, AttachmentIndexPOJO.class);
            System.out.println("[pojo ok] display=" + pojo.getDisplay() + " data=" + pojo.getData());
            CommonAttachmentIndex index = CommonAttachmentIndex.getInstance(pojo);
            System.out.println("[index ok] " + index.getPojo().getDisplay());
        } catch (Throwable t) {
            System.out.println("[fail] " + t);
            t.printStackTrace();
        }
    }
}
