/**
 * 每个内置提示的确定性原始程序合成。不使用捆绑或第三方音频资源。
 *
 * <p>{@link dev.modvoxel.client.audio.synth.ProceduralSoundLibrary} 是公共外观：它标准化 ids，按声音系列调度并提供确定性的通用后备线索。系列合成器是内聚包私有协作者：</p>
 * <ul>
 * <li>{@code MaterialSynth} 配合 {@code modvoxel:audio/synth/materials.json} 用于方块材料和互动方块。</li>
 * <li>{@code EntitySynth} 加上实体声部/生物/对象合成器，用于实体原型。</li>
 * <li>其他家庭为 {@code PlayerSynth}、{@code ItemSynth}、{@code CombatSynth}、{@code UiSynth}、{@code WeatherSynth}、{@code AmbientSynth}、{@code MusicSynth}、{@code EventSynth}；{@code SynthFx} 拥有共享的纹理助手。</li>
 * <li>{@code Dsp}、{@code DspOscillators}、{@code DspFilters} 和 {@code DspMastering} 提供免分配确定性 DSP 原语和响度/峰值安全整理。</li>
 * </ul>
 *
 * <p>对于给定的 id、采样率和种子，所有生成器都是确定性的；输出经过削波保护、边缘淡入淡出，并归一化到记录的 RMS/峰值目标。合成仅在音频线程或预热线程上运行，不在游戏线程或渲染线程上运行。</p>
 */
package dev.modvoxel.client.audio.synth;
