use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;

pub const VERSION: &str = "0.1.0";

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_MainActivity_nativeVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let value = env.new_string(VERSION).expect("JNI string allocation failed");
    value.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_MainActivity_nativeNormalizeIndent(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let source: String = env.get_string(&input)
        .map(|value| value.into())
        .unwrap_or_default();

    let normalized = source
        .lines()
        .map(|line| line.trim_end_matches(|character| character == ' ' || character == '\t'))
        .collect::<Vec<_>>()
        .join("\n");

    let output = env.new_string(normalized).expect("JNI string allocation failed");
    output.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_MainActivity_nativeCountLines(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jni::sys::jint {
    let source: String = env.get_string(&input)
        .map(|value| value.into())
        .unwrap_or_default();
    if source.is_empty() { 1 } else { source.lines().count() as jni::sys::jint }
}
