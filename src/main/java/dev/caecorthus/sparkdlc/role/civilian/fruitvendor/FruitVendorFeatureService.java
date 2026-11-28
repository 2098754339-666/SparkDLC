package dev.caecorthus.sparkdlc.role.civilian.fruitvendor;

/**
 * Registers the Fruit Vendor's server services in a fixed order: the shop, the coins and their visibility
 * ({@link FruitVendorService}), then the banana peel's slip and its round clean-up ({@link BananaPeelService}).
 * She has no payload, no component and no witch skill.
 * 按固定顺序注册水果贩的服务端服务：商店、金币及其可见性（{@link FruitVendorService}），然后是香蕉皮的滑倒与对局清理
 * （{@link BananaPeelService}）。她没有数据包、没有组件，也没有魔女技能。
 */
public final class FruitVendorFeatureService {
    private static boolean registered;

    private FruitVendorFeatureService() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        FruitVendorService.register();
        BananaPeelService.register();
    }
}
