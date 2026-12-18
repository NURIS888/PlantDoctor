"""Baseline experiment: lightweight MobileNetV2 for potato leaf disease.
Exp A: train on PlantVillage (lab), test on held-out lab images.
Exp B: test same model on PlantDoc field images (domain gap).
Exp C: fine-tune on half of the field images, test on the other half.
Then convert to TFLite int8 and measure size and CPU latency."""
import os, glob, json, time, random
import numpy as np
import tensorflow as tf
from PIL import Image

SEED = 42
random.seed(SEED); np.random.seed(SEED); tf.random.set_seed(SEED)
IMG = int(os.environ.get("IMG", 128))          # use 224 on Colab
WEIGHTS = os.environ.get("WEIGHTS") or None   # set WEIGHTS=imagenet on Colab
CLASSES = ["early_blight", "late_blight", "healthy"]
PV = os.environ.get("PV", "data/plantvillage/raw/color")
PD = os.environ.get("PD", "data/plantdoc")
OUT = os.environ.get("OUT", "out")
os.makedirs(OUT, exist_ok=True)

def load(paths):
    X = np.zeros((len(paths), IMG, IMG, 3), np.uint8)
    for i, p in enumerate(paths):
        X[i] = np.asarray(Image.open(p).convert("RGB").resize((IMG, IMG), Image.BILINEAR))
    return X

# ---- PlantVillage (lab) ----
pv_files, pv_y = [], []
for c, d in [(0, "Potato___Early_blight"), (1, "Potato___Late_blight"), (2, "Potato___healthy")]:
    fs = sorted(glob.glob(f"{PV}/{d}/*"))
    pv_files += fs; pv_y += [c] * len(fs)
pv_y = np.array(pv_y)
idx = np.arange(len(pv_files)); rng = np.random.default_rng(SEED)
tr, va, te = [], [], []
for c in range(3):  # stratified 80/10/10
    ci = rng.permutation(idx[pv_y == c]); n = len(ci)
    tr += list(ci[: int(.8 * n)]); va += list(ci[int(.8 * n): int(.9 * n)]); te += list(ci[int(.9 * n):])
Xpv = load(pv_files)
Xtr, ytr, Xva, yva, Xte, yte = Xpv[tr], pv_y[tr], Xpv[va], pv_y[va], Xpv[te], pv_y[te]

# ---- PlantDoc (field), potato only: early & late blight ----
pd_files, pd_y = [], []
for c, d in [(0, "Potato leaf early blight"), (1, "Potato leaf late blight")]:
    fs = sorted(glob.glob(f"{PD}/train/{d}/*") + glob.glob(f"{PD}/test/{d}/*"))
    fs = [f for f in fs if f.lower().endswith((".jpg", ".jpeg", ".png"))]
    pd_files += fs; pd_y += [c] * len(fs)
pd_y = np.array(pd_y)
ok = []
for i, f in enumerate(pd_files):
    try:
        Image.open(f).verify(); ok.append(i)
    except Exception:
        pass
pd_files = [pd_files[i] for i in ok]; pd_y = pd_y[ok]
Xpd = load(pd_files)
# split field images 50/50 (stratified): fine-tune half / evaluation half
ft, ev = [], []
for c in range(2):
    ci = rng.permutation(np.where(pd_y == c)[0]); h = len(ci) // 2
    ft += list(ci[:h]); ev += list(ci[h:])
Xft, yft, Xev, yev = Xpd[ft], pd_y[ft], Xpd[ev], pd_y[ev]

aug = tf.keras.Sequential([
    tf.keras.layers.RandomFlip("horizontal_and_vertical"),
    tf.keras.layers.RandomRotation(0.15),
    tf.keras.layers.RandomZoom(0.15),
    tf.keras.layers.RandomContrast(0.2),
    tf.keras.layers.RandomBrightness(0.2, value_range=(0, 255)),
])

def build():
    inp = tf.keras.Input((IMG, IMG, 3))
    x = aug(inp)
    x = tf.keras.layers.Rescaling(1 / 127.5, offset=-1)(x)
    base = tf.keras.applications.MobileNetV2(input_shape=(IMG, IMG, 3), alpha=float(os.environ.get("ALPHA", 0.35)),
                                             include_top=False, weights=WEIGHTS)
    for l in base.layers if WEIGHTS is None else []:  # from-scratch training: faster BN statistics
        if isinstance(l, tf.keras.layers.BatchNormalization):
            l.momentum = 0.9
    x = base(x)
    x = tf.keras.layers.GlobalAveragePooling2D()(x)
    x = tf.keras.layers.Dropout(0.2)(x)
    out = tf.keras.layers.Dense(3, activation="softmax")(x)
    return tf.keras.Model(inp, out)

def ds(X, y, shuffle):
    d = tf.data.Dataset.from_tensor_slices((X.astype("float32"), y))
    if shuffle: d = d.shuffle(len(X), seed=SEED)
    return d.batch(32).prefetch(2)

# oversample the small 'healthy' class instead of class weights
hi = np.where(ytr == 2)[0]
Xtr_b = np.concatenate([Xtr] + [Xtr[hi]] * 5); ytr_b = np.concatenate([ytr] + [ytr[hi]] * 5)
model = build()
model.compile(tf.keras.optimizers.Adam(2e-3), loss="sparse_categorical_crossentropy", metrics=["accuracy"])
EPOCHS = int(os.environ.get("EPOCHS", 30))
t0 = time.time()
hist = model.fit(ds(Xtr_b, ytr_b, True), validation_data=ds(Xva, yva, False), epochs=EPOCHS,
                 verbose=2,
                 callbacks=[tf.keras.callbacks.ReduceLROnPlateau(patience=4, factor=0.5),
                            tf.keras.callbacks.EarlyStopping(patience=8, restore_best_weights=True)])
train_min = (time.time() - t0) / 60

def evaluate(X, y):
    p = model.predict(X.astype("float32"), batch_size=64, verbose=0).argmax(1)
    cm = np.zeros((3, 3), int)
    for a, b in zip(y, p): cm[a, b] += 1
    return float((p == y).mean()), cm.tolist()

res = {"n_pv": {"train": len(tr), "val": len(va), "test": len(te)},
       "n_pd": {"total": len(pd_files), "finetune": len(ft), "eval": len(ev),
                "per_class": np.bincount(pd_y).tolist()},
       "epochs_run": len(hist.history["loss"]), "train_minutes": round(train_min, 1),
       "params": int(model.count_params())}
res["A_lab_test_acc"], res["A_lab_cm"] = evaluate(Xte, yte)
res["B_field_eval_acc"], res["B_field_cm"] = evaluate(Xev, yev)
res["B_field_all_acc"], _ = evaluate(Xpd, pd_y)
model.save(f"{OUT}/lab_model.keras")

# ---- Exp C: fine-tune on half of field images (mixed with lab data to avoid forgetting) ----
Xmix = np.concatenate([Xft, Xft, Xft, Xtr]); ymix = np.concatenate([yft, yft, yft, ytr])
model.compile(tf.keras.optimizers.Adam(3e-4), loss="sparse_categorical_crossentropy", metrics=["accuracy"])
model.fit(ds(Xmix, ymix, True), epochs=int(os.environ.get("FT_EPOCHS", 10)), verbose=2)
res["C_field_eval_acc_after_ft"], res["C_field_cm"] = evaluate(Xev, yev)
res["C_lab_test_acc_after_ft"], _ = evaluate(Xte, yte)

# ---- TFLite: float32 and int8 ----
def rep():
    for i in range(0, 200):
        yield [Xtr[i:i + 1].astype("float32")]
conv = tf.lite.TFLiteConverter.from_keras_model(model)
f32 = conv.convert(); open(f"{OUT}/model_f32.tflite", "wb").write(f32)
conv = tf.lite.TFLiteConverter.from_keras_model(model)
conv.optimizations = [tf.lite.Optimize.DEFAULT]; conv.representative_dataset = rep
conv.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS_INT8]
conv.inference_input_type = tf.uint8; conv.inference_output_type = tf.uint8
i8 = conv.convert(); open(f"{OUT}/model_int8.tflite", "wb").write(i8)
res["size_f32_kb"] = round(len(f32) / 1024, 1); res["size_int8_kb"] = round(len(i8) / 1024, 1)

interp = tf.lite.Interpreter(model_content=i8, num_threads=1); interp.allocate_tensors()
inp, out = interp.get_input_details()[0], interp.get_output_details()[0]
in_scale, in_zp = inp["quantization"]
def quant(x):  # pixel 0..255 -> model integer format, the same as the Android app does
    return np.clip(np.round(x.astype(np.float32) / in_scale) + in_zp, 0, 255).astype(np.uint8)
def tfl_pred(X):
    ps = []
    for x in X:
        interp.set_tensor(inp["index"], quant(x)[None]); interp.invoke()
        ps.append(interp.get_tensor(out["index"])[0].argmax())
    return np.array(ps)
res["int8_lab_test_acc"] = float((tfl_pred(Xte) == yte).mean())
res["int8_field_eval_acc"] = float((tfl_pred(Xev) == yev).mean())
times = []
for x in Xte[:100]:
    t = time.perf_counter(); interp.set_tensor(inp["index"], quant(x)[None]); interp.invoke(); times.append(time.perf_counter() - t)
res["int8_latency_ms_1thread"] = round(1000 * float(np.median(times)), 2)
json.dump(res, open(f"{OUT}/results.json", "w"), indent=2)
print(json.dumps(res, indent=2))
