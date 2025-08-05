package com.example.redes;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private LinearLayout layersContainer;
    private TextView requestText, responseText;
    private ToggleButton modelSwitch;

    private class NetworkLayer {
        private final String name;
        private final String[] protocols;

        public NetworkLayer(String name, String[] protocols) {
            this.name = name;
            this.protocols = protocols;
        }

        public String getName() {
            return name;
        }

        public String[] getProtocols() {
            return protocols;
        }
    }

    private static class ProtocolEntry {
        String nome;
        String exemplo;

        ProtocolEntry(String nome, String exemplo) {
            this.nome = nome;
            this.exemplo = exemplo;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        layersContainer = findViewById(R.id.layers_container);
        requestText = findViewById(R.id.request_text);
        responseText = findViewById(R.id.response_text);
        modelSwitch = findViewById(R.id.model_switch);

        modelSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> updateLayersDisplay(isChecked));

        updateLayersDisplay(false);
    }

    private List<ProtocolEntry> loadExtraProtocols(String layerName) {
        List<ProtocolEntry> extras = new ArrayList<>();
        // Remove acentos e caracteres especiais
        String normalizedLayerName = Normalizer.normalize(layerName, Normalizer.Form.NFD)
                .replaceAll("[^\\p{ASCII}]", "")
                .toLowerCase();
        String filename = normalizedLayerName + ".json";
        Log.d("MainActivity", "Tentando carregar: " + filename);

        try {
            InputStream is = getAssets().open(filename);
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            StringBuilder json = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                json.append(line);
            }
            Log.d("MainActivity", "Conteúdo do arquivo: " + json.toString());

            JSONArray array = new JSONArray(json.toString());
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                extras.add(new ProtocolEntry(obj.getString("nome"), obj.getString("exemplo")));
            }
        } catch (IOException e) {
            Log.e("MainActivity", "Erro ao ler arquivo: " + filename, e);
        } catch (JSONException e) {
            Log.e("MainActivity", "Erro ao parsear JSON: " + filename, e);
        }

        Log.d("MainActivity", "Protocolos extras carregados: " + extras.size());
        return extras;
    }
    private void updateLayersDisplay(boolean useTcpIpModel) {
        layersContainer.removeAllViews();
        List<NetworkLayer> layers = useTcpIpModel ? getTcpIpLayers() : getOsiLayers();
        Map<String, List<CheckBox>> layerCheckboxes = new LinkedHashMap<>();

        for (NetworkLayer layer : layers) {
            View layerItem = LayoutInflater.from(this).inflate(R.layout.layer_item, layersContainer, false);
            Button layerButton = layerItem.findViewById(R.id.layer_button);
            Button moreButton = layerItem.findViewById(R.id.more_button);
            LinearLayout protocolsContainer = layerItem.findViewById(R.id.protocols_container);

            layerButton.setText(layer.getName());
            layerButton.setBackgroundColor(Color.parseColor("#3F51B5"));
            layerButton.setTextColor(Color.WHITE);
            layerButton.setAllCaps(false);

            List<CheckBox> currentLayerCheckboxes = new ArrayList<>();
            layerCheckboxes.put(layer.getName(), currentLayerCheckboxes);

            for (String protocol : layer.protocols) {
                CheckBox checkBox = new CheckBox(this);
                checkBox.setText(protocol);
                checkBox.setTextColor(Color.BLACK);
                checkBox.setTag(layer.getName());
                protocolsContainer.addView(checkBox);
                currentLayerCheckboxes.add(checkBox);

                checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (isChecked) {
                        for (CheckBox cb : layerCheckboxes.get(layer.getName())) {
                            if (cb != checkBox) cb.setChecked(false);
                        }
                        updateProtocolStack();
                    }
                });
            }

            moreButton.setOnClickListener(v -> {
                List<ProtocolEntry> extras = loadExtraProtocols(layer.getName());

                if (extras.isEmpty()) {
                    Toast.makeText(MainActivity.this,
                            "Nenhum protocolo adicional disponível para " + layer.getName(),
                            Toast.LENGTH_SHORT).show();
                    return;
                }

                String[] nomes = new String[extras.size()];
                for (int i = 0; i < extras.size(); i++) {
                    nomes[i] = extras.get(i).nome;
                }

                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Protocolos adicionais - " + layer.getName())
                        .setItems(nomes, (dialog, which) -> {
                            // ... resto do código permanece o mesmo
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });

            layerButton.setOnClickListener(v -> {
                Log.d("MainActivity", "Layer button clicked: " + layer.getName());
                if (protocolsContainer.getVisibility() == View.VISIBLE) {
                    protocolsContainer.setVisibility(View.GONE);
                } else {
                    protocolsContainer.setVisibility(View.VISIBLE);
                }
            });

            layersContainer.addView(layerItem);
        }
    }

    private void updateProtocolStack() {
        String[] layersOrder = modelSwitch.isChecked()
                ? new String[]{"Acesso à Rede", "Internet", "Transporte", "Aplicação"}
                : new String[]{"Física", "Enlace", "Rede", "Transporte", "Sessão", "Apresentação", "Aplicação"};

        SpannableStringBuilder finalBuilder = buildNestedStructure(layersOrder, 0);

        requestText.setText(finalBuilder);
        responseText.setText(new SpannableStringBuilder(finalBuilder));
    }

    private SpannableStringBuilder buildNestedStructure(String[] layersOrder, int index) {
        if (index >= layersOrder.length) return new SpannableStringBuilder();

        String layerName = layersOrder[index];
        String selectedProtocol = findSelectedProtocol(layerName);

        if (selectedProtocol == null) return buildNestedStructure(layersOrder, index + 1);

        String content = getProtocolDetailsStructured(selectedProtocol);
        SpannableStringBuilder innerPayload = buildNestedStructure(layersOrder, index + 1);

        StringBuilder layerBlock = new StringBuilder();
        layerBlock.append(selectedProtocol).append(" (\n");

        String[] lines = content.split("\n");
        for (String line : lines) {
            layerBlock.append("  ").append(line).append(",\n");
        }

        if (innerPayload.length() > 0) {
            // Indenta o payload
            String indentedPayload = innerPayload.toString().replaceAll("(?m)^", "  ");
            layerBlock.append("  payload=").append(indentedPayload).append("\n");
        }

        layerBlock.append(")");

        SpannableStringBuilder coloredBlock = new SpannableStringBuilder(layerBlock.toString());
        int color = getColorForLayer(layerName);
        coloredBlock.setSpan(new android.text.style.ForegroundColorSpan(color), 0, coloredBlock.length(), android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

        return coloredBlock;
    }

    private List<NetworkLayer> getOsiLayers() {
        List<NetworkLayer> layers = new ArrayList<>();

        layers.add(new NetworkLayer("Aplicação", new String[]{
                "HTTP", "FTP", "SMTP", "DNS", "DHCP"
        }));

        layers.add(new NetworkLayer("Apresentação", new String[]{
                "SSL/TLS", "MIME", "XDR"
        }));

        layers.add(new NetworkLayer("Sessão", new String[]{
                "NetBIOS", "RPC", "PAP"
        }));

        layers.add(new NetworkLayer("Transporte", new String[]{
                "TCP", "UDP"
        }));

        layers.add(new NetworkLayer("Rede", new String[]{
                "IP", "ICMP"
        }));

        layers.add(new NetworkLayer("Enlace", new String[]{
                "Ethernet", "PPP"
        }));

        layers.add(new NetworkLayer("Física", new String[]{
                "Wi-Fi", "RJ45", "Conexão Jesus Bola de Neve"
        }));

        return layers;
    }

    private List<NetworkLayer> getTcpIpLayers() {
        List<NetworkLayer> layers = new ArrayList<>();

        layers.add(new NetworkLayer("Aplicação", new String[]{
                "HTTP", "FTP", "SMTP", "DNS", "DHCP"
        }));

        layers.add(new NetworkLayer("Transporte", new String[]{
                "TCP", "UDP"
        }));

        layers.add(new NetworkLayer("Internet", new String[]{
                "IP", "ICMP"
        }));

        layers.add(new NetworkLayer("Acesso à Rede", new String[]{
                "Ethernet", "Wi-Fi"
        }));

        return layers;
    }

    private String findSelectedProtocol(String layerName) {
        for (int i = 0; i < layersContainer.getChildCount(); i++) {
            View layerItem = layersContainer.getChildAt(i);
            Button layerButton = layerItem.findViewById(R.id.layer_button);

            if (layerButton.getText().toString().equals(layerName)) {
                LinearLayout protocolsContainer = layerItem.findViewById(R.id.protocols_container);
                for (int j = 0; j < protocolsContainer.getChildCount(); j++) {
                    View protocolView = protocolsContainer.getChildAt(j);
                    if (protocolView instanceof CheckBox) {
                        CheckBox checkBox = (CheckBox) protocolView;
                        if (checkBox.isChecked()) {
                            return checkBox.getText().toString();
                        }
                    }
                }
            }
        }
        return null;
    }

    private int getColorForLayer(String layerName) {
        switch (layerName) {
            case "Aplicação":
                return Color.parseColor("#1976D2"); // Azul
            case "Apresentação":
                return Color.parseColor("#388E3C"); // Verde escuro
            case "Sessão":
                return Color.parseColor("#FBC02D"); // Amarelo
            case "Transporte":
                return Color.parseColor("#D32F2F"); // Vermelho
            case "Rede":
            case "Internet":
                return Color.parseColor("#7B1FA2"); // Roxo
            case "Enlace":
            case "Acesso à Rede":
                return Color.parseColor("#F57C00"); // Laranja
            case "Física":
                return Color.parseColor("#455A64"); // Cinza azulado
            default:
                return Color.BLACK;
        }
    }

    private String getProtocolDetailsStructured(String protocol) {
        switch (protocol) {
            case "HTTP":
                return "method=GET\npath=/index.html\nversion=HTTP/1.1\nhost=www.exemplo.com";
            case "FTP":
                return "command=USER\nargument=anonymous";
            case "SMTP":
                return "command=MAIL FROM\naddress=user@example.com";
            case "DNS":
                return "query=example.com\ntype=A";
            case "DHCP":
                return "messageType=DISCOVER\ntransactionID=0x12345678";
            case "SSL/TLS":
                return "handshake=ClientHello\nversion=TLS 1.2";
            case "MIME":
                return "type=text/html\ncharset=UTF-8";
            case "XDR":
                return "encoding=XDR\nalignment=4bytes";
            case "NetBIOS":
                return "session=Established\nname=MY-PC";
            case "RPC":
                return "procedure=GetStatus\nprogram=100";
            case "PAP":
                return "authentication=PAP\nstate=Request Sent";
            case "TCP":
                return "srcPort=54321\ndstPort=80\nflags=SYN";
            case "UDP":
                return "srcPort=67\ndstPort=68\nlength=512";
            case "IP":
                return "version=4\nsrc=192.168.1.1\ndst=8.8.8.8";
            case "ICMP":
                return "type=Echo Request\ncode=0\nchecksum=0xf7a3";
            case "Ethernet":
                return "src=00:1A:2B:3C:4D:5E\ndst=00:0A:95:9D:68:16\ntype=IPv4";
            case "PPP":
                return "protocol=LCP\ncode=Configure-Request";
            case "Wi-Fi":
                return "ssid=MinhaRede\nbssid=00:11:22:33:44:55";
            case "RJ45":
                return "cabo=RJ45\npinos=8";
            case "Conexão Jesus Bola de Neve":
                return "transmissão=espiritual\nprotocolo=fé";
            default:
                return "dados=" + protocol + "_data";
        }
    }
}