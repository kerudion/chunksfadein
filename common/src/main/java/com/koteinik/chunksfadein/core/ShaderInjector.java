package com.koteinik.chunksfadein.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ShaderInjector {
	public static final ShaderInjector EMPTY_INJECTOR = new ShaderInjector();

	private static final Pattern IN_VAR = Pattern.compile("(?m)^\\h*(?:layout\\s*\\([^)]*\\)\\s*)?(?:flat\\s+|smooth\\s+|noperspective\\s+|centroid\\s+)?in\\s+");
	private static final Pattern OUT_VAR = Pattern.compile("(?m)^\\h*(?:layout\\s*\\([^)]*\\)\\s*)?(?:flat\\s+|smooth\\s+|noperspective\\s+|centroid\\s+)?out\\s+");
	private static final Pattern VERSION = Pattern.compile("(?m)^\\h*#version[^\\n]*(?:\\s*#extension[^\\n]*)*");

	private final List<Function<String, String>> transformations = new ArrayList<>();

	public void replace(String what, String... code) {
		transformations.add((src) -> replaceParts(src, src.replace(replaceParts(src, what), String.join("\n", code))));
	}

	public void insertAfterDefines(String... code) {
		insertAfterDefines(false, code);
	}

	public void insertAfterUniforms(String... code) {
		insertAfterUniforms(false, code);
	}

	public void insertAfterInVars(String... code) {
		insertAfterInVars(false, code);
	}

	public void insertAfterOutVars(String... code) {
		insertAfterOutVars(false, code);
	}

	public void insertAfterStr(String str, String... code) {
		insertAfterStr(str, false, code);
	}

	public void insertAfterDefines(boolean first, String... code) {
		transformations.add(insertAfter("\n#define ", first, code));
	}

	public void insertAfterUniforms(boolean first, String... code) {
		transformations.add(insertAfter("\nuniform ", first, code));
	}

	public void insertAfterInVars(boolean first, String... code) {
		transformations.add(insertAfter(IN_VAR, first, code));
	}

	public void insertAfterOutVars(boolean first, String... code) {
		transformations.add(insertAfter(OUT_VAR, first, code));
	}

	public void insertAfterVersion(String... code) {
		transformations.add(insertAfter(VERSION, false, code));
	}

	public void insertAfterStr(String str, boolean first, String... code) {
		transformations.add(insertAfter(str, first, code));
	}

	public void appendToFunction(String function, String... code) {
		transformations.add((src) -> {
			String indentation = getIndentation(0);
			String toInsert = applyIndentation(indentation, code);

			return insertToFunction(src, toInsert, function, -1);
		});
	}

	public void prependToFunction(String function, String... code) {
		transformations.add((src) -> {
			String indentation = getIndentation(0);
			String toInsert = applyIndentation(indentation, code);

			return insertToFunction(src, toInsert, function, 1);
		});
	}

	private static String applyIndentation(String indentation, String... code) {
		return "\n" + indentation + String.join("\n" + indentation, code);
	}

	private static Function<String, String> insertAfter(String what, boolean first, String... code) {
		return (src) -> {
			int idx = first ? src.indexOf(what) : src.lastIndexOf(what);
			if (idx == -1) return src;

			return insertAfterLine(src, idx, code);
		};
	}

	private static Function<String, String> insertAfter(Pattern pattern, boolean first, String... code) {
		return (src) -> {
			Matcher matcher = pattern.matcher(src);

			int idx = -1;
			while (matcher.find()) {
				idx = matcher.start();
				if (first) break;
			}
			if (idx == -1) return src;

			return insertAfterLine(src, idx, code);
		};
	}

	private static String insertAfterLine(String src, int idx, String... code) {
		String indentation = getIndentationForLine(src, idx);
		int newlineIdx = src.indexOf("\n", idx);
		if (newlineIdx == -1) newlineIdx = src.length();

		String toInsert = applyIndentation(indentation, code);

		toInsert = replaceParts(src, toInsert);
		return insertAt(newlineIdx, src, toInsert);
	}

	private static String insertToFunction(String src, String code, String function, int offset) {
		int functionIdx = src.indexOf(function);
		if (functionIdx == -1)
			throw new IllegalStateException("Failed to append code, function '" + function + "' was not found!");

		int firstBracketIdx = src.indexOf('{', functionIdx);
		int bracketCount = 0;

		code = replaceParts(src, code);

		if (offset > 0)
			return insertAt(firstBracketIdx + offset, src, code);
		else if (offset < 0)
			for (int i = firstBracketIdx; i < src.length(); i++) {
				char symbol = src.charAt(i);
				if (symbol == '{')
					bracketCount++;
				else if (symbol == '}')
					bracketCount--;

				if (bracketCount == 0)
					return insertAt(i + offset, src, code);
			}

		throw new IllegalStateException("Failed to append code, end of function '" + function + "' was not found!");
	}

	public String get(String code) {
		for (Function<String, String> function : transformations)
			code = function.apply(code);

		return code;
	}

	public void copyFrom(ShaderInjector injector) {
		transformations.addAll(injector.transformations);
	}

	private static String getIndentationForLine(String str, int pos) {
		String indentation = "";

		for (int i = pos; i >= 0; i--) {
			char ch = str.charAt(i);
			if (ch == '\n')
				break;

			if (ch == ' ' || ch == '\t')
				indentation += ch;
		}

		return indentation;
	}

	private static String getIndentation(int bracketCount) {
		String str = "";
		for (int i = 0; i < bracketCount + 1; i++)
			str += "    ";

		return str;
	}

	private static String insertAt(int i, String original, String target) {
		return original.substring(0, i) + target + original.substring(i);
	}

	private static String replaceParts(String shaderCode, String toInject) {
		String id = shaderCode.contains("_draw_id")
			? "_draw_id"
			: "_vert_mesh_id";
		toInject = toInject.replace("{mesh_id}", id);

		String fragColor = shaderCode.contains("fragColor")
			? "fragColor"
			: "out_FragColor";
		toInject = toInject.replace("{frag_color}", fragColor);

		String color = shaderCode.contains("diffuseColor")
			? "diffuseColor"
			: "color";
		toInject = toInject.replace("{color}", color);

		String fadeFactor = shaderCode.contains("v_fadeFactor")
			? "v_fadeFactor"
			: "fadeFactor";
		toInject = toInject.replace("{fade_factor}", fadeFactor);

		String cameraOffset = shaderCode.contains("u_CameraOffset")
			? " - u_CameraOffset"
			: "";
		toInject = toInject.replace("{camera_offset}", cameraOffset);

		return toInject;
	}
}
