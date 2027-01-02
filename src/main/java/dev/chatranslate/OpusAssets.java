package dev.chatranslate;
abstract class OpusAssets {
    private static final String EN = "en-ru/resolve/e050376e960175e8ddc5cff85025dc8436cddd68/";
    private static final String RU = "ru-en/resolve/afe8c6c738ec81b6d033fd8f44f9678a639a7c67/";
    static final class Asset {
        final String repo,name,hash;
        final long size;
        Asset(String repo,String name,long size,String hash) {
            this.repo=repo; this.name=name; this.size=size; this.hash=hash;
        }
    }
    static final Asset[] FILES = {
        new Asset(EN,"tokenizer.json",7205388,"981cd3d9fef6bb4dda8082afda716b65deb6717cb3ef35ac0b57002c09dec2bb"),
        new Asset(EN,"onnx/encoder_model_quantized.onnx",51628446,"97f28d8295d231b7da721ded06fa8c034787df2122cd8f85b904abdc4d15bd53"),
        new Asset(EN,"onnx/decoder_model_quantized.onnx",58560874,"7e4e602c31130176b086cd4bf31d6d08d44a6a367617e910870e0ea3e5408574"),
        new Asset(RU,"onnx/encoder_model_quantized.onnx",51628446,"c10df0466540534bb70c4402d539c349b8bfa9968184cad89f51408cf13e7eb7"),
        new Asset(RU,"onnx/decoder_model_quantized.onnx",58560874,"d880abf58612013815554ef55c98d0f28b68190b2cb6f65c39d6e834f51dda8c")
    };
}
