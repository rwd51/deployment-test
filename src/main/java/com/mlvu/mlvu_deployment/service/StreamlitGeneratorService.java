// service/StreamlitGeneratorService.java
package com.mlvu.mlvu_deployment.service;

import com.mlvu.mlvu_deployment.dto.ModelAnalysisResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class StreamlitGeneratorService {

    public String generateStreamlitApp(String modelName, String description, ModelAnalysisResult analysis) {
        log.info("Generating Streamlit app for model: {}, framework: {}", modelName, analysis.getFramework());

        String template = getStreamlitTemplate();
        
        return template
                .replace("{{MODEL_NAME}}", escapeForPython(modelName))
                .replace("{{MODEL_DESCRIPTION}}", escapeForPython(description != null ? description : "Machine Learning Model"))
                .replace("{{MODEL_TYPE}}", analysis.getModelType())
                .replace("{{FRAMEWORK}}", analysis.getFramework())
                .replace("{{FRAMEWORK_IMPORTS}}", generateImports(analysis.getFramework()))
                .replace("{{MODEL_LOADING_CODE}}", generateModelLoadingCode(analysis))
                .replace("{{INPUT_WIDGETS}}", generateInputWidgets())
                .replace("{{PREDICTION_DISPLAY}}", generatePredictionDisplay(analysis.getModelType()));
    }

    private String generateImports(String framework) {
        StringBuilder imports = new StringBuilder();
        
        // Common imports
        imports.append("import pandas as pd\n");
        imports.append("import numpy as np\n");
        
        // Framework-specific imports
        switch (framework) {
            case "sklearn":
                imports.append("import joblib\n");
                imports.append("import pickle\n");
                break;
            case "pytorch":
                imports.append("import torch\n");
                imports.append("import torch.nn as nn\n");
                break;
            case "tensorflow":
                imports.append("import tensorflow as tf\n");
                break;
            case "xgboost":
                imports.append("import xgboost as xgb\n");
                break;
            case "lightgbm":
                imports.append("import lightgbm as lgb\n");
                break;
        }
        
        return imports.toString();
    }

    private String generateModelLoadingCode(ModelAnalysisResult analysis) {
        String framework = analysis.getFramework();
        
        StringBuilder code = new StringBuilder();
        code.append("        # Load model based on detected framework: ").append(framework).append("\n");
        code.append("        import os\n");
        code.append("        \n");
        
        switch (framework) {
            case "sklearn":
                code.append("        # Try to load scikit-learn model\n");
                code.append("        for file_name in ['model.pkl', 'model.joblib']:\n");
                code.append("            if os.path.exists(file_name):\n");
                code.append("                import joblib\n");
                code.append("                self.model = joblib.load(file_name)\n");
                code.append("                return self.model\n");
                code.append("        \n");
                code.append("        # Try pickle as fallback\n");
                code.append("        model_files = [f for f in os.listdir('.') if f.endswith('.pkl')]\n");
                code.append("        if model_files:\n");
                code.append("            import pickle\n");
                code.append("            with open(model_files[0], 'rb') as f:\n");
                code.append("                self.model = pickle.load(f)\n");
                code.append("                return self.model\n");
                break;
                
            case "pytorch":
                code.append("        # Try to load PyTorch model\n");
                code.append("        import torch\n");
                code.append("        device = torch.device('cuda' if torch.cuda.is_available() else 'cpu')\n");
                code.append("        \n");
                code.append("        model_files = [f for f in os.listdir('.') if f.endswith(('.pt', '.pth'))]\n");
                code.append("        if model_files:\n");
                code.append("            self.model = torch.load(model_files[0], map_location=device)\n");
                code.append("            if hasattr(self.model, 'eval'):\n");
                code.append("                self.model.eval()\n");
                code.append("            return self.model\n");
                break;
                
            case "tensorflow":
                code.append("        # Try to load TensorFlow model\n");
                code.append("        import tensorflow as tf\n");
                code.append("        \n");
                code.append("        # Try .h5 files first\n");
                code.append("        model_files = [f for f in os.listdir('.') if f.endswith('.h5')]\n");
                code.append("        if model_files:\n");
                code.append("            self.model = tf.keras.models.load_model(model_files[0])\n");
                code.append("            return self.model\n");
                break;
                
            default:
                code.append("        # Generic model loading - find any model files\n");
                code.append("        model_files = [f for f in os.listdir('.') if f.endswith(('.pkl', '.pt', '.h5'))]\n");
                code.append("        if model_files:\n");
                code.append("            st.warning(f'Found model files: {model_files}. Please implement loading logic in model.py')\n");
                code.append("        else:\n");
                code.append("            st.error('No model files found. Please upload your trained model.')\n");
                break;
        }
        
        code.append("        \n");
        code.append("        raise FileNotFoundError('No compatible model file found')\n");
        
        return code.toString();
    }

    private String generateInputWidgets() {
        return "# Generate input widgets dynamically\n" +
               "st.sidebar.header(\"🔧 Input Parameters\")\n" +
               "\n" +
               "# Try to get input schema from model\n" +
               "try:\n" +
               "    if hasattr(model, 'get_input_schema'):\n" +
               "        schema = model.get_input_schema()\n" +
               "        inputs = {}\n" +
               "        \n" +
               "        for field_name, field_config in schema.items():\n" +
               "            field_type = field_config.get('type', 'number')\n" +
               "            field_label = field_name.replace('_', ' ').title()\n" +
               "            \n" +
               "            if field_type == 'number':\n" +
               "                min_val = field_config.get('min', 0.0)\n" +
               "                max_val = field_config.get('max', 100.0)\n" +
               "                default_val = field_config.get('default', min_val)\n" +
               "                \n" +
               "                inputs[field_name] = st.sidebar.slider(\n" +
               "                    field_label,\n" +
               "                    min_value=float(min_val),\n" +
               "                    max_value=float(max_val),\n" +
               "                    value=float(default_val)\n" +
               "                )\n" +
               "            elif field_type == 'select':\n" +
               "                options = field_config.get('options', ['Option 1', 'Option 2'])\n" +
               "                inputs[field_name] = st.sidebar.selectbox(field_label, options)\n" +
               "            else:\n" +
               "                inputs[field_name] = st.sidebar.text_input(field_label)\n" +
               "    else:\n" +
               "        # Default input widgets if no schema available\n" +
               "        st.sidebar.warning('⚠️ No input schema found. Using default inputs.')\n" +
               "        inputs = {}\n" +
               "        inputs['feature_1'] = st.sidebar.number_input('Feature 1', value=0.0)\n" +
               "        inputs['feature_2'] = st.sidebar.number_input('Feature 2', value=0.0)\n" +
               "        inputs['feature_3'] = st.sidebar.number_input('Feature 3', value=0.0)\n" +
               "        \n" +
               "except Exception as e:\n" +
               "    st.sidebar.error(f'Error generating inputs: {str(e)}')\n" +
               "    inputs = {}\n" +
               "    inputs['input_value'] = st.sidebar.number_input('Input Value', value=0.0)\n";
    }

    private String generatePredictionDisplay(String modelType) {
        StringBuilder code = new StringBuilder();
        
        code.append("# Make prediction\n");
        code.append("if st.sidebar.button('🚀 Make Prediction', type='primary', use_container_width=True):\n");
        code.append("    try:\n");
        code.append("        with st.spinner('Making prediction...'):\n");
        code.append("            # Convert inputs to DataFrame\n");
        code.append("            input_df = pd.DataFrame([inputs])\n");
        code.append("            \n");
        code.append("            # Make prediction\n");
        code.append("            prediction = model.predict(input_df)\n");
        code.append("        \n");
        code.append("        # Display results\n");
        code.append("        st.subheader('🎯 Prediction Results')\n");
        code.append("        \n");
        
        if ("classification".equals(modelType)) {
            code.append("        # Classification results\n");
            code.append("        st.success(f'**Predicted Class:** {prediction[0]}')\n");
            code.append("        \n");
            code.append("        # Try to show prediction probabilities\n");
            code.append("        try:\n");
            code.append("            if hasattr(model.model, 'predict_proba'):\n");
            code.append("                probabilities = model.model.predict_proba(input_df)[0]\n");
            code.append("                \n");
            code.append("                if hasattr(model.model, 'classes_'):\n");
            code.append("                    classes = model.model.classes_\n");
            code.append("                    prob_df = pd.DataFrame({\n");
            code.append("                        'Class': classes,\n");
            code.append("                        'Probability': probabilities\n");
            code.append("                    }).sort_values('Probability', ascending=False)\n");
            code.append("                    \n");
            code.append("                    st.write('**Prediction Probabilities:**')\n");
            code.append("                    st.dataframe(prob_df, use_container_width=True)\n");
            code.append("                    \n");
            code.append("                    # Create probability chart\n");
            code.append("                    fig = px.bar(prob_df, x='Class', y='Probability', \n");
            code.append("                               title='Prediction Probabilities')\n");
            code.append("                    st.plotly_chart(fig, use_container_width=True)\n");
            code.append("        except Exception as prob_error:\n");
            code.append("            st.info('Prediction probabilities not available')\n");
            
        } else if ("regression".equals(modelType)) {
            code.append("        # Regression results\n");
            code.append("        st.success(f'**Predicted Value:** {prediction[0]:.4f}')\n");
            code.append("        \n");
            code.append("        # Create gauge chart\n");
            code.append("        fig = go.Figure(go.Indicator(\n");
            code.append("            mode = 'gauge+number',\n");
            code.append("            value = prediction[0],\n");
            code.append("            title = {'text': 'Prediction'},\n");
            code.append("            gauge = {\n");
            code.append("                'axis': {'range': [None, max(100, abs(prediction[0]) * 1.5)]},\n");
            code.append("                'bar': {'color': 'darkblue'},\n");
            code.append("                'steps': [\n");
            code.append("                    {'range': [0, abs(prediction[0]) * 0.7], 'color': 'lightgray'},\n");
            code.append("                    {'range': [abs(prediction[0]) * 0.7, abs(prediction[0])], 'color': 'gray'}\n");
            code.append("                ]\n");
            code.append("            }\n");
            code.append("        ))\n");
            code.append("        st.plotly_chart(fig, use_container_width=True)\n");
            
        } else {
            code.append("        # Generic prediction display\n");
            code.append("        st.success(f'**Prediction:** {prediction[0]}')\n");
            code.append("        \n");
            code.append("        # Show additional info if available\n");
            code.append("        if len(prediction) > 1:\n");
            code.append("            st.write('**Additional outputs:**')\n");
            code.append("            for i, val in enumerate(prediction[1:], 1):\n");
            code.append("                st.write(f'Output {i}: {val}')\n");
        }
        
        code.append("        \n");
        code.append("    except Exception as e:\n");
        code.append("        st.error(f'❌ Prediction failed: {str(e)}')\n");
        code.append("        with st.expander('🔍 View error details'):\n");
        code.append("            st.code(str(e))\n");
        
        return code.toString();
    }

    private String escapeForPython(String text) {
        if (text == null) return "";
        return text.replace("\"", "\\\"").replace("'", "\\'").replace("\n", "\\n");
    }

    private String getStreamlitTemplate() {
        return "import streamlit as st\n" +
               "import plotly.express as px\n" +
               "import plotly.graph_objects as go\n" +
               "{{FRAMEWORK_IMPORTS}}" +
               "import traceback\n" +
               "from model import MLModel\n" +
               "\n" +
               "# Page configuration\n" +
               "st.set_page_config(\n" +
               "    page_title=\"{{MODEL_NAME}}\",\n" +
               "    page_icon=\"🤖\",\n" +
               "    layout=\"wide\",\n" +
               "    initial_sidebar_state=\"expanded\"\n" +
               ")\n" +
               "\n" +
               "# Custom CSS\n" +
               "st.markdown('''\n" +
               "<style>\n" +
               "    .main-header {\n" +
               "        font-size: 3rem;\n" +
               "        color: #1f77b4;\n" +
               "        text-align: center;\n" +
               "        margin-bottom: 2rem;\n" +
               "    }\n" +
               "    .metric-card {\n" +
               "        background-color: #f0f2f6;\n" +
               "        padding: 1rem;\n" +
               "        border-radius: 0.5rem;\n" +
               "        border-left: 4px solid #1f77b4;\n" +
               "    }\n" +
               "</style>\n" +
               "''', unsafe_allow_html=True)\n" +
               "\n" +
               "# Header\n" +
               "st.markdown('<h1 class=\"main-header\">🤖 {{MODEL_NAME}}</h1>', unsafe_allow_html=True)\n" +
               "st.markdown(\"**{{MODEL_DESCRIPTION}}**\")\n" +
               "\n" +
               "# Model info\n" +
               "col1, col2, col3 = st.columns(3)\n" +
               "with col1:\n" +
               "    st.metric(\"🔧 Framework\", \"{{FRAMEWORK}}\")\n" +
               "with col2:\n" +
               "    st.metric(\"📊 Type\", \"{{MODEL_TYPE}}\")\n" +
               "with col3:\n" +
               "    st.metric(\"⚡ Status\", \"Active\")\n" +
               "\n" +
               "st.markdown(\"---\")\n" +
               "\n" +
               "# Load model\n" +
               "@st.cache_resource\n" +
               "def load_model():\n" +
               "    try:\n" +
               "        model = MLModel()\n" +
               "{{MODEL_LOADING_CODE}}" +
               "        return model, None\n" +
               "    except Exception as e:\n" +
               "        return None, str(e)\n" +
               "\n" +
               "# Initialize model\n" +
               "with st.spinner('🔄 Loading model...'):\n" +
               "    model, load_error = load_model()\n" +
               "\n" +
               "if load_error:\n" +
               "    st.error(f'❌ **Model loading failed:** {load_error}')\n" +
               "    st.info('💡 **Tip:** Make sure your model.py file implements the MLModel class with load_model() and predict() methods.')\n" +
               "    st.stop()\n" +
               "\n" +
               "st.success('✅ Model loaded successfully!')\n" +
               "\n" +
               "# Input section\n" +
               "{{INPUT_WIDGETS}}\n" +
               "\n" +
               "# Prediction section\n" +
               "col1, col2 = st.columns([2, 1])\n" +
               "\n" +
               "with col1:\n" +
               "    {{PREDICTION_DISPLAY}}\n" +
               "\n" +
               "with col2:\n" +
               "    st.subheader(\"📋 Input Summary\")\n" +
               "    if 'inputs' in locals():\n" +
               "        st.json(inputs)\n" +
               "    \n" +
               "    st.subheader(\"ℹ️ Model Info\")\n" +
               "    st.markdown(f\"**Framework:** {{FRAMEWORK}}\")\n" +
               "    st.markdown(f\"**Type:** {{MODEL_TYPE}}\")\n" +
               "    \n" +
               "    if st.button(\"📄 Show Model Code\"):\n" +
               "        with st.expander(\"Model Implementation\", expanded=True):\n" +
               "            try:\n" +
               "                with open('model.py', 'r') as f:\n" +
               "                    st.code(f.read(), language='python')\n" +
               "            except:\n" +
               "                st.write(\"model.py not found\")\n" +
               "\n" +
               "# Footer\n" +
               "st.markdown(\"---\")\n" +
               "st.markdown(\"\"\"\n" +
               "<div style='text-align: center; color: #666;'>\n" +
               "    🚀 <strong>Deployed with MLVU Platform</strong><br>\n" +
               "    Automated ML Model Deployment Made Simple\n" +
               "</div>\n" +
               "\"\"\", unsafe_allow_html=True)\n";
    }
}