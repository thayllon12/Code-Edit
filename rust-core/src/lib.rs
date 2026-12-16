use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use mlua::{Lua, Variadic, Value};
use std::sync::{Arc, Mutex};

pub const VERSION: &str = "0.2.0";

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_MainActivity_nativeVersion(mut env: JNIEnv, _class: JClass) -> jstring {
    env.new_string(VERSION).expect("JNI string allocation failed").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_MainActivity_nativeNormalizeIndent(mut env: JNIEnv, _class: JClass, input: JString) -> jstring {
    let source: String = env.get_string(&input).map(|value| value.into()).unwrap_or_default();
    let normalized = source.lines()
        .map(|line| line.trim_end_matches(|character| character == ' ' || character == '\t'))
        .collect::<Vec<_>>().join("\n");
    env.new_string(normalized).expect("JNI string allocation failed").into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_MainActivity_nativeCountLines(mut env: JNIEnv, _class: JClass, input: JString) -> jint {
    let source: String = env.get_string(&input).map(|value| value.into()).unwrap_or_default();
    if source.is_empty() { 1 } else { source.lines().count() as jint }
}

#[no_mangle]
pub extern "system" fn Java_com_codeedit_app_RunnerActivity_nativeRunLuau(mut env: JNIEnv, _class: JClass, input: JString) -> jstring {
    let source: String = env.get_string(&input).map(|value| value.into()).unwrap_or_default();
    let output = Arc::new(Mutex::new(String::new()));
    let captured = output.clone();
    let result = (|| -> Result<(), mlua::Error> {
        let lua = Lua::new();
        let print = lua.create_function(move |_, values: Variadic<Value>| {
            let line = values.iter().map(|value| match value {
                Value::String(text) => text.to_string_lossy(),
                other => format!("{other:?}"),
            }).collect::<Vec<_>>().join("\t");
            if let Ok(mut buffer) = captured.lock() {
                buffer.push_str(&line);
                buffer.push('\n');
            }
            Ok(())
        })?;
        lua.globals().set("print", print)?;
        lua.load(&source).set_name("CodeEdit Luau").exec()
    })();
    let mut text = output.lock().map(|value| value.clone()).unwrap_or_default();
    if let Err(error) = result { text.push_str(&format!("\n{error}")); }
    else if text.trim().is_empty() { text.push_str("Execution finished successfully."); }
    env.new_string(text).expect("JNI string allocation failed").into_raw()
}
